import { FlutterAbility, FlutterEngine } from '@ohos/flutter_ohos';
import { GeneratedPluginRegistrant } from '../plugins/GeneratedPluginRegistrant';
import { AgyPocketOhosPlugin } from '../plugins/AgyPocketOhosPlugin';

export default class EntryAbility extends FlutterAbility {
  private agyPocketPlugin: AgyPocketOhosPlugin | null = null;

  configureFlutterEngine(flutterEngine: FlutterEngine) {
    super.configureFlutterEngine(flutterEngine);
    GeneratedPluginRegistrant.registerWith(flutterEngine);
    this.agyPocketPlugin = new AgyPocketOhosPlugin(this.context);
    this.agyPocketPlugin.attach(flutterEngine);
  }

  onDestroy(): void {
    if (this.agyPocketPlugin !== null) {
      this.agyPocketPlugin.dispose();
      this.agyPocketPlugin = null;
    }
    super.onDestroy();
  }
}
