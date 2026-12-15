import 'package:flutter/material.dart';
import '../../core/theme/zyntro_theme.dart';

class ZyntroSkeletonBox extends StatefulWidget {
  const ZyntroSkeletonBox({
    super.key,
    this.width,
    this.height,
    this.borderRadius = 4,
  });

  final double? width;
  final double? height;
  final double borderRadius;

  @override
  State<ZyntroSkeletonBox> createState() => _ZyntroSkeletonBoxState();
}

class _ZyntroSkeletonBoxState extends State<ZyntroSkeletonBox>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller;
  late final Animation<double> _opacity;

  bool get _isWidgetTest =>
      WidgetsBinding.instance.runtimeType.toString().contains('Test');

  @override
  void initState() {
    super.initState();
    _controller = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 900),
    );
    _opacity = Tween<double>(begin: 0.45, end: 1.0).animate(
      CurvedAnimation(parent: _controller, curve: Curves.easeInOut),
    );

    if (_isWidgetTest) {
      // Keep skeleton static in widget tests so tester.pumpAndSettle() never hangs.
      _controller.value = 0.5;
    } else {
      _controller.repeat(reverse: true);
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final boxColor = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;

    return FadeTransition(
      opacity: _opacity,
      child: Container(
        width: widget.width,
        height: widget.height,
        decoration: BoxDecoration(
          color: boxColor,
          borderRadius: BorderRadius.circular(widget.borderRadius),
        ),
      ),
    );
  }
}

class ZyntroProductGridSkeleton extends StatelessWidget {
  const ZyntroProductGridSkeleton({
    super.key,
    this.itemCount = 6,
    this.crossAxisCount = 2,
  });

  final int itemCount;
  final int crossAxisCount;

  @override
  Widget build(BuildContext context) {
    return GridView.builder(
      shrinkWrap: true,
      physics: const NeverScrollableScrollPhysics(),
      gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
        crossAxisCount: crossAxisCount,
        crossAxisSpacing: 12,
        mainAxisSpacing: 12,
        childAspectRatio: 0.62,
      ),
      itemCount: itemCount,
      itemBuilder: (context, _) {
        return Container(
          padding: const EdgeInsetsDirectional.all(10),
          decoration: BoxDecoration(
            color: Theme.of(context).cardColor,
            borderRadius: BorderRadius.circular(ZyntroRadii.card),
          ),
          child: const Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                flex: 5,
                child: ZyntroSkeletonBox(
                  width: double.infinity,
                  height: double.infinity,
                  borderRadius: ZyntroRadii.media,
                ),
              ),
              SizedBox(height: 10),
              ZyntroSkeletonBox(height: 10, width: 64),
              SizedBox(height: 6),
              ZyntroSkeletonBox(height: 12, width: double.infinity),
              SizedBox(height: 6),
              ZyntroSkeletonBox(height: 10, width: 92),
              Spacer(),
              ZyntroSkeletonBox(height: 14, width: 84),
              SizedBox(height: 8),
              ZyntroSkeletonBox(
                height: 34,
                width: double.infinity,
                borderRadius: ZyntroRadii.button,
              ),
            ],
          ),
        );
      },
    );
  }
}

class ZyntroReviewsSkeleton extends StatelessWidget {
  const ZyntroReviewsSkeleton({
    super.key,
    this.itemCount = 3,
  });

  final int itemCount;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        for (var i = 0; i < itemCount; i++)
          Container(
            width: double.infinity,
            margin: const EdgeInsets.only(bottom: 10),
            padding: const EdgeInsetsDirectional.all(12),
            decoration: BoxDecoration(
              color: Theme.of(context).cardColor,
              borderRadius: BorderRadius.circular(ZyntroRadii.card),
            ),
            child: const Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    ZyntroSkeletonBox(height: 12, width: 96),
                    ZyntroSkeletonBox(
                      height: 16,
                      width: 78,
                      borderRadius: ZyntroRadii.badge,
                    ),
                  ],
                ),
                SizedBox(height: 8),
                ZyntroSkeletonBox(height: 12, width: 82),
                SizedBox(height: 8),
                ZyntroSkeletonBox(height: 13, width: 160),
                SizedBox(height: 6),
                ZyntroSkeletonBox(height: 11, width: double.infinity),
                SizedBox(height: 4),
                ZyntroSkeletonBox(height: 11, width: 210),
              ],
            ),
          ),
      ],
    );
  }
}

class ZyntroProductDetailSkeleton extends StatelessWidget {
  const ZyntroProductDetailSkeleton({super.key});

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;

    return ListView(
      padding: const EdgeInsetsDirectional.fromSTEB(16, 12, 16, 100),
      children: [
        const Row(
          children: [
            ZyntroSkeletonBox(height: 34, width: 78, borderRadius: 20),
            SizedBox(width: 8),
            ZyntroSkeletonBox(height: 34, width: 102, borderRadius: 20),
            SizedBox(width: 8),
            ZyntroSkeletonBox(height: 34, width: 92, borderRadius: 20),
            SizedBox(width: 8),
            ZyntroSkeletonBox(height: 34, width: 74, borderRadius: 20),
          ],
        ),
        const SizedBox(height: 12),
        const ZyntroSkeletonBox(
          height: 280,
          width: double.infinity,
          borderRadius: ZyntroRadii.card,
        ),
        const SizedBox(height: 10),
        const Row(
          children: [
            ZyntroSkeletonBox(width: 56, height: 56, borderRadius: 10),
            SizedBox(width: 8),
            ZyntroSkeletonBox(width: 56, height: 56, borderRadius: 10),
            SizedBox(width: 8),
            ZyntroSkeletonBox(width: 56, height: 56, borderRadius: 10),
          ],
        ),
        const SizedBox(height: 16),
        const ZyntroSkeletonBox(height: 22, width: double.infinity),
        const SizedBox(height: 8),
        const ZyntroSkeletonBox(height: 14, width: 240),
        const SizedBox(height: 12),
        const ZyntroSkeletonBox(height: 28, width: 150),
        const SizedBox(height: 10),
        const ZyntroSkeletonBox(height: 16, width: 132),
        const SizedBox(height: 16),
        Container(
          padding: const EdgeInsetsDirectional.all(14),
          decoration: BoxDecoration(
            color: Theme.of(context).cardColor,
            borderRadius: BorderRadius.circular(ZyntroRadii.card),
          ),
          child: const Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              ZyntroSkeletonBox(height: 12, width: 84),
              SizedBox(height: 10),
              Row(
                children: [
                  ZyntroSkeletonBox(
                    height: 34,
                    width: 78,
                    borderRadius: 20,
                  ),
                  SizedBox(width: 8),
                  ZyntroSkeletonBox(
                    height: 34,
                    width: 86,
                    borderRadius: 20,
                  ),
                  SizedBox(width: 8),
                  ZyntroSkeletonBox(
                    height: 34,
                    width: 74,
                    borderRadius: 20,
                  ),
                ],
              ),
            ],
          ),
        ),
        const SizedBox(height: 14),
        Container(
          padding: const EdgeInsetsDirectional.all(14),
          decoration: BoxDecoration(
            color: Theme.of(context).cardColor,
            borderRadius: BorderRadius.circular(ZyntroRadii.card),
          ),
          child: const Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  ZyntroSkeletonBox(height: 14, width: 140),
                  ZyntroSkeletonBox(height: 14, width: 72),
                ],
              ),
              SizedBox(height: 10),
              ZyntroSkeletonBox(height: 12, width: 190),
            ],
          ),
        ),
        const SizedBox(height: 20),
        const ZyntroSkeletonBox(height: 16, width: 150),
        const SizedBox(height: 10),
        Container(
          decoration: BoxDecoration(
            color: Theme.of(context).cardColor,
            borderRadius: BorderRadius.circular(ZyntroRadii.card),
          ),
          child: Column(
            children: [
              for (var i = 0; i < 4; i++)
                Container(
                  padding: const EdgeInsetsDirectional.symmetric(
                    horizontal: 12,
                    vertical: 12,
                  ),
                  decoration: BoxDecoration(
                    border: i < 3
                        ? Border(bottom: BorderSide(color: borderColor))
                        : null,
                  ),
                  child: const Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      ZyntroSkeletonBox(height: 12, width: 110),
                      ZyntroSkeletonBox(height: 12, width: 84),
                    ],
                  ),
                ),
            ],
          ),
        ),
        const SizedBox(height: 20),
        const ZyntroSkeletonBox(height: 18, width: 150),
        const SizedBox(height: 10),
        const ZyntroReviewsSkeleton(itemCount: 2),
      ],
    );
  }
}
