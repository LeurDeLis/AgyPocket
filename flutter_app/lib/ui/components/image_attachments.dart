import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../../core/models/models.dart';
import '../../theme/app_theme.dart';

typedef ImageBytesFetcher = Future<Uint8List?> Function(String url);

class AuthorizedRemoteImage extends StatefulWidget {
  const AuthorizedRemoteImage({
    super.key,
    required this.url,
    required this.fetcher,
    this.fit = BoxFit.cover,
  });

  final String url;
  final ImageBytesFetcher fetcher;
  final BoxFit fit;

  @override
  State<AuthorizedRemoteImage> createState() => _AuthorizedRemoteImageState();
}

class _AuthorizedRemoteImageState extends State<AuthorizedRemoteImage> {
  late Future<Uint8List?> _future;

  @override
  void initState() {
    super.initState();
    _future = widget.fetcher(widget.url);
  }

  @override
  void didUpdateWidget(covariant AuthorizedRemoteImage oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.url != widget.url) {
      _future = widget.fetcher(widget.url);
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return FutureBuilder<Uint8List?>(
      future: _future,
      builder: (context, snap) {
        if (snap.connectionState == ConnectionState.waiting) {
          return Center(
            child: SizedBox(
              width: 18,
              height: 18,
              child: CircularProgressIndicator(strokeWidth: 2, color: c.textMuted),
            ),
          );
        }
        final bytes = snap.data;
        if (bytes == null || bytes.isEmpty) {
          return Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(Icons.broken_image_outlined, color: c.textMuted, size: 22),
              const SizedBox(height: 4),
              Text('图片加载失败', style: TextStyle(color: c.textMuted, fontSize: 11)),
            ],
          );
        }
        return Image.memory(bytes, fit: widget.fit, gaplessPlayback: true);
      },
    );
  }
}

class MessageAttachmentGrid extends StatelessWidget {
  const MessageAttachmentGrid({
    super.key,
    required this.attachments,
    required this.baseUrl,
    required this.fetcher,
    required this.onImageClick,
    this.maxWidth,
  });

  final List<MediaAttachment> attachments;
  final String baseUrl;
  final ImageBytesFetcher fetcher;
  final void Function(List<MediaAttachment> images, int index) onImageClick;
  final double? maxWidth;

  @override
  Widget build(BuildContext context) {
    if (attachments.isEmpty || baseUrl.isEmpty) return const SizedBox.shrink();
    final c = AgyPocketColors.of(context);

    Widget content;
    if (attachments.length == 1) {
      final att = attachments.first;
      content = GestureDetector(
        onTap: () => onImageClick(attachments, 0),
        child: Container(
          constraints: const BoxConstraints(minWidth: 160, maxWidth: 250, minHeight: 100, maxHeight: 220),
          decoration: BoxDecoration(
            color: c.surfaceRaised,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: c.border, width: 0.6),
          ),
          clipBehavior: Clip.antiAlias,
          child: Stack(
            children: [
              SizedBox(
                width: 240,
                height: 180,
                child: AuthorizedRemoteImage(url: att.fullUrl(baseUrl), fetcher: fetcher),
              ),
              Positioned(
                top: 6,
                left: 6,
                child: _SourceBadge(text: att.sourceBadge),
              ),
            ],
          ),
        ),
      );
    } else {
      final rows = <Widget>[];
      for (var i = 0; i < attachments.length; i += 2) {
        final left = attachments[i];
        final right = (i + 1 < attachments.length) ? attachments[i + 1] : null;
        rows.add(Row(
          children: [
            Expanded(
              child: _gridTile(c, left, i),
            ),
            const SizedBox(width: 6),
            Expanded(
              child: right != null ? _gridTile(c, right, i + 1) : const SizedBox.shrink(),
            ),
          ],
        ));
        if (i + 2 < attachments.length) rows.add(const SizedBox(height: 6));
      }
      content = Column(children: rows);
    }

    if (maxWidth != null) {
      return ConstrainedBox(constraints: BoxConstraints(maxWidth: maxWidth!), child: content);
    }
    return content;
  }

  Widget _gridTile(AgyPocketColors c, MediaAttachment att, int idx) {
    return GestureDetector(
      onTap: () => onImageClick(attachments, idx),
      child: AspectRatio(
        aspectRatio: 1.15,
        child: Container(
          decoration: BoxDecoration(
            color: c.surfaceRaised,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: c.border, width: 0.6),
          ),
          clipBehavior: Clip.antiAlias,
          child: Stack(
            fit: StackFit.expand,
            children: [
              AuthorizedRemoteImage(url: att.fullUrl(baseUrl), fetcher: fetcher),
              Positioned(top: 5, left: 5, child: _SourceBadge(text: att.sourceBadge)),
            ],
          ),
        ),
      ),
    );
  }
}

class _SourceBadge extends StatelessWidget {
  const _SourceBadge({required this.text});
  final String text;

  @override
  Widget build(BuildContext context) {
    if (text.isEmpty) return const SizedBox.shrink();
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
      decoration: BoxDecoration(
        color: const Color(0xAA0C0D0F),
        borderRadius: BorderRadius.circular(5),
      ),
      child: Text(
        text,
        style: const TextStyle(color: Color(0xFFF2F3F5), fontSize: 10, fontWeight: FontWeight.w500),
      ),
    );
  }
}

class PendingImagesStrip extends StatelessWidget {
  const PendingImagesStrip({
    super.key,
    required this.images,
    required this.uploadProgressText,
    required this.onRemove,
  });

  final List<PickedLocalImage> images;
  final String? uploadProgressText;
  final void Function(String id) onRemove;

  @override
  Widget build(BuildContext context) {
    if (images.isEmpty && (uploadProgressText == null || uploadProgressText!.isEmpty)) {
      return const SizedBox.shrink();
    }
    final c = AgyPocketColors.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (uploadProgressText != null && uploadProgressText!.isNotEmpty) ...[
          Row(
            children: [
              SizedBox(
                width: 13,
                height: 13,
                child: CircularProgressIndicator(strokeWidth: 2, color: c.accent),
              ),
              const SizedBox(width: 8),
              Text(
                uploadProgressText!,
                style: TextStyle(color: c.accent, fontSize: 12, fontWeight: FontWeight.w500),
              ),
            ],
          ),
          const SizedBox(height: 6),
        ],
        if (images.isNotEmpty)
          SizedBox(
            height: 68,
            child: ListView.separated(
              scrollDirection: Axis.horizontal,
              itemCount: images.length,
              separatorBuilder: (_, _) => const SizedBox(width: 8),
              itemBuilder: (_, idx) {
                final img = images[idx];
                return SizedBox(
                  width: 64,
                  height: 64,
                  child: Stack(
                    fit: StackFit.expand,
                    children: [
                      ClipRRect(
                        borderRadius: BorderRadius.circular(8),
                        child: Container(
                          decoration: BoxDecoration(
                            border: Border.all(color: c.borderStrong, width: 1),
                            borderRadius: BorderRadius.circular(8),
                          ),
                          child: Image.memory(Uint8List.fromList(img.bytes), fit: BoxFit.cover),
                        ),
                      ),
                      Positioned(
                        top: 3,
                        right: 3,
                        child: GestureDetector(
                          onTap: () => onRemove(img.id),
                          child: Container(
                            width: 20,
                            height: 20,
                            decoration: const BoxDecoration(
                              color: Color(0xCC111214),
                              shape: BoxShape.circle,
                            ),
                            alignment: Alignment.center,
                            child: const Icon(Icons.close_rounded, color: Colors.white, size: 13),
                          ),
                        ),
                      ),
                    ],
                  ),
                );
              },
            ),
          ),
      ],
    );
  }
}

class ImageViewerOverlay extends StatefulWidget {
  const ImageViewerOverlay({
    super.key,
    required this.images,
    required this.initialIndex,
    required this.baseUrl,
    required this.fetcher,
    required this.isSaving,
    required this.onSaveClick,
    required this.onDismiss,
  });

  final List<MediaAttachment> images;
  final int initialIndex;
  final String baseUrl;
  final ImageBytesFetcher fetcher;
  final bool isSaving;
  final void Function(MediaAttachment att) onSaveClick;
  final VoidCallback onDismiss;

  @override
  State<ImageViewerOverlay> createState() => _ImageViewerOverlayState();
}

class _ImageViewerOverlayState extends State<ImageViewerOverlay> {
  late final PageController _pageController;
  late int _currentPage;

  @override
  void initState() {
    super.initState();
    _currentPage = widget.initialIndex.clamp(0, widget.images.length - 1);
    _pageController = PageController(initialPage: _currentPage);
  }

  @override
  void dispose() {
    _pageController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final current = widget.images[_currentPage];

    return Material(
      color: const Color(0xF50B0C0E),
      child: Stack(
        children: [
          PageView.builder(
            controller: _pageController,
            itemCount: widget.images.length,
            onPageChanged: (i) => setState(() => _currentPage = i),
            itemBuilder: (_, i) {
              return InteractiveViewer(
                minScale: 1.0,
                maxScale: 4.5,
                child: Center(
                  child: AuthorizedRemoteImage(
                    url: widget.images[i].fullUrl(widget.baseUrl),
                    fetcher: widget.fetcher,
                    fit: BoxFit.contain,
                  ),
                ),
              );
            },
          ),
          Positioned(
            top: 0,
            left: 0,
            right: 0,
            child: Container(
              color: const Color(0x99000000),
              padding: EdgeInsets.fromLTRB(12, MediaQuery.of(context).padding.top + 10, 12, 10),
              child: Row(
                children: [
                  IconButton(
                    onPressed: widget.onDismiss,
                    style: IconButton.styleFrom(backgroundColor: const Color(0x44FFFFFF)),
                    icon: const Icon(Icons.close_rounded, color: Colors.white),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          current.filename,
                          style: const TextStyle(color: Colors.white, fontSize: 14, fontWeight: FontWeight.w500),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                        Text(
                          widget.images.length > 1
                              ? '${current.sourceBadge} · ${_currentPage + 1}/${widget.images.length}'
                              : current.sourceBadge,
                          style: const TextStyle(color: Color(0xFFB8BDC7), fontSize: 12),
                        ),
                      ],
                    ),
                  ),
                  InkWell(
                    onTap: widget.isSaving ? null : () => widget.onSaveClick(current),
                    borderRadius: BorderRadius.circular(10),
                    child: Container(
                      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                      decoration: BoxDecoration(
                        color: c.accentSoft.withValues(alpha: 0.25),
                        borderRadius: BorderRadius.circular(10),
                        border: Border.all(color: c.accentBorder),
                      ),
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          if (widget.isSaving)
                            SizedBox(
                              width: 14,
                              height: 14,
                              child: CircularProgressIndicator(strokeWidth: 2, color: c.accent),
                            )
                          else
                            Icon(Icons.download_outlined, color: c.accent, size: 16),
                          const SizedBox(width: 6),
                          Text(
                            widget.isSaving ? '保存中' : '保存到相册',
                            style: const TextStyle(color: Colors.white, fontSize: 12.5, fontWeight: FontWeight.w500),
                          ),
                        ],
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
          Positioned(
            bottom: MediaQuery.of(context).padding.bottom + 18,
            left: 0,
            right: 0,
            child: const Text(
              '双指捏合可缩放查看图片',
              textAlign: TextAlign.center,
              style: TextStyle(color: Color(0x99FFFFFF), fontSize: 12),
            ),
          ),
        ],
      ),
    );
  }
}
