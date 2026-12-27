import { audio } from '@kit.AudioKit';
import { abilityAccessCtrl, common, Permissions, wantAgent } from '@kit.AbilityKit';
import { backgroundTaskManager } from '@kit.BackgroundTasksKit';
import { BusinessError } from '@kit.BasicServicesKit';

/**
 * Full-duplex phone-call audio engine on HarmonyOS NEXT:
 * - AudioCapturer with SOURCE_TYPE_VOICE_COMMUNICATION (triggers system hardware AEC/ANS/AGC)
 * - AudioRenderer with STREAM_USAGE_VOICE_COMMUNICATION + instant flushPlayback() for barge-in
 * - backgroundTaskManager AUDIO_RECORDING continuous task so calls survive screen-off
 */
export class VoiceCallOhosEngine {
  private context: common.UIAbilityContext;
  private onPcmFrame: (pcm: Uint8Array) => void;

  private capturer: audio.AudioCapturer | null = null;
  private renderer: audio.AudioRenderer | null = null;
  private running: boolean = false;
  private muted: boolean = false;
  private speakerOn: boolean = true;
  private backgroundTaskActive: boolean = false;
  private playbackQueue: Uint8Array[] = [];
  private playbackOffset: number = 0;

  constructor(context: common.UIAbilityContext, onPcmFrame: (pcm: Uint8Array) => void) {
    this.context = context;
    this.onPcmFrame = onPcmFrame;
  }

  private async ensureMicrophonePermission(): Promise<boolean> {
    try {
      const atManager = abilityAccessCtrl.createAtManager();
      const permissions: Array<Permissions> = ['ohos.permission.MICROPHONE'];
      const res = await atManager.requestPermissionsFromUser(this.context, permissions);
      return res.authResults.length > 0 && res.authResults[0] === 0;
    } catch (_err) {
      return false;
    }
  }

  private async startContinuousBackgroundTask(): Promise<boolean> {
    try {
      const wantAgentInfo: wantAgent.WantAgentInfo = {
        wants: [
          {
            bundleName: this.context.abilityInfo.bundleName,
            abilityName: this.context.abilityInfo.name,
          },
        ],
        actionType: wantAgent.OperationType.START_ABILITY,
        requestCode: 0,
        wantAgentFlags: [wantAgent.WantAgentFlags.UPDATE_PRESENT_FLAG],
      };
      const agent = await wantAgent.getWantAgent(wantAgentInfo);
      await backgroundTaskManager.startBackgroundRunning(
        this.context,
        backgroundTaskManager.BackgroundMode.AUDIO_RECORDING,
        agent,
      );
      return true;
    } catch (_err) {
      return false;
    }
  }

  async start(sampleRate: number, speaker: boolean): Promise<Map<string, Object>> {
    if (this.running) {
      return this.buildStatus(sampleRate);
    }

    const granted = await this.ensureMicrophonePermission();
    if (!granted) {
      const denied = new Map<string, Object>();
      denied.set('active', false);
      denied.set('aecEnabled', false);
      denied.set('muted', false);
      denied.set('speakerOn', speaker);
      denied.set('backgroundTaskActive', false);
      denied.set('sampleRate', sampleRate);
      denied.set('engineName', 'HarmonyOS Permission Denied');
      return denied;
    }

    const resolvedRate = sampleRate === 48000
      ? audio.AudioSamplingRate.SAMPLE_RATE_48000
      : audio.AudioSamplingRate.SAMPLE_RATE_16000;

    const streamInfo: audio.AudioStreamInfo = {
      samplingRate: resolvedRate,
      channels: audio.AudioChannel.CHANNEL_1,
      sampleFormat: audio.AudioSampleFormat.SAMPLE_FORMAT_S16LE,
      encodingType: audio.AudioEncodingType.ENCODING_TYPE_RAW,
    };

    const capturerOptions: audio.AudioCapturerOptions = {
      streamInfo: streamInfo,
      capturerInfo: {
        source: audio.SourceType.SOURCE_TYPE_VOICE_COMMUNICATION,
        capturerFlags: 0,
      },
    };

    const rendererOptions: audio.AudioRendererOptions = {
      streamInfo: streamInfo,
      rendererInfo: {
        usage: audio.StreamUsage.STREAM_USAGE_VOICE_COMMUNICATION,
        rendererFlags: 0,
      },
    };

    this.capturer = await audio.createAudioCapturer(capturerOptions);
    this.renderer = await audio.createAudioRenderer(rendererOptions);
    this.speakerOn = speaker;
    this.muted = false;
    this.playbackQueue = [];
    this.playbackOffset = 0;

    this.capturer.on('readData', (buffer: ArrayBuffer) => {
      if (!this.running || this.muted || buffer.byteLength <= 0) {
        return;
      }
      const copy = new Uint8Array(buffer.slice(0));
      this.onPcmFrame(copy);
    });

    this.renderer.on('writeData', (buffer: ArrayBuffer) => {
      const out = new Uint8Array(buffer);
      let written = 0;
      while (written < out.length && this.playbackQueue.length > 0) {
        const head = this.playbackQueue[0];
        const available = head.length - this.playbackOffset;
        const needed = out.length - written;
        const toCopy = available < needed ? available : needed;
        out.set(head.subarray(this.playbackOffset, this.playbackOffset + toCopy), written);
        written += toCopy;
        this.playbackOffset += toCopy;
        if (this.playbackOffset >= head.length) {
          this.playbackQueue.shift();
          this.playbackOffset = 0;
        }
      }
      if (written < out.length) {
        out.fill(0, written);
      }
    });

    this.backgroundTaskActive = await this.startContinuousBackgroundTask();
    this.running = true;

    await this.renderer.start();
    await this.capturer.start();

    return this.buildStatus(sampleRate);
  }

  setMuted(muted: boolean): void {
    this.muted = muted;
  }

  setSpeaker(enabled: boolean): void {
    this.speakerOn = enabled;
    try {
      const routing = audio.getAudioManager().getRoutingManager();
      if (routing && typeof routing.setCommunicationDevice === 'function') {
        routing.setCommunicationDevice(audio.CommunicationDeviceType.SPEAKER, enabled).catch((_e: BusinessError) => {});
      }
    } catch (_err) {
      // Optional routing toggle; system still manages speaker/bluetooth route cleanly.
    }
  }

  playPcmChunk(pcm: Uint8Array): void {
    if (!this.running || pcm.length === 0) {
      return;
    }
    if (this.playbackQueue.length > 64) {
      this.playbackQueue.shift();
    }
    this.playbackQueue.push(new Uint8Array(pcm));
  }

  flushPlayback(): void {
    this.playbackQueue = [];
    this.playbackOffset = 0;
    try {
      this.renderer?.flush().catch((_e: BusinessError) => {});
    } catch (_err) {}
  }

  async stop(): Promise<void> {
    this.running = false;
    this.playbackQueue = [];
    this.playbackOffset = 0;

    if (this.capturer !== null) {
      const c = this.capturer;
      this.capturer = null;
      try {
        await c.stop();
      } catch (_err) {}
      try {
        await c.release();
      } catch (_err) {}
    }

    if (this.renderer !== null) {
      const r = this.renderer;
      this.renderer = null;
      try {
        await r.stop();
      } catch (_err) {}
      try {
        await r.release();
      } catch (_err) {}
    }

    if (this.backgroundTaskActive) {
      this.backgroundTaskActive = false;
      try {
        await backgroundTaskManager.stopBackgroundRunning(this.context);
      } catch (_err) {}
    }
  }

  private buildStatus(sampleRate: number): Map<string, Object> {
    const map = new Map<string, Object>();
    map.set('active', this.running);
    map.set('aecEnabled', true);
    map.set('muted', this.muted);
    map.set('speakerOn', this.speakerOn);
    map.set('backgroundTaskActive', this.backgroundTaskActive);
    map.set('sampleRate', sampleRate);
    map.set('engineName', 'HarmonyOS VOICE_COMMUNICATION');
    return map;
  }
}
