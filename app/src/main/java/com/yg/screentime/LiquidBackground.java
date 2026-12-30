package com.yg.screentime;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * 液态玻璃底：一层浅色渐变 + 几个大光斑。
 * 光斑本身用 RadialGradient 画，边缘自带柔化，不需要额外模糊，滚动时不掉帧。
 */
class LiquidBackground extends View {

    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] baseColors;
    private final int[] blobColors;
    private final int blobAlpha;
    private boolean built;

    LiquidBackground(Context c) {
        super(c);
        boolean dark = UiTheme.isDark(c);
        baseColors = dark
                ? new int[]{0xFF0B1020, 0xFF15112B, 0xFF0B1B1A}
                : new int[]{0xFFEDF2FF, 0xFFF6F0FF, 0xFFEFFCFA};
        blobColors = dark
                ? new int[]{0xFF2563EB, 0xFF7C3AED, 0xFF0D9488, 0xFFDB2777}
                : new int[]{0xFF9EC5FF, 0xFFC9B6FF, 0xFFA9EFD8, 0xFFF8C6E0};
        blobAlpha = dark ? 0x4D : 0x3D;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            return;
        }
        base.setShader(new LinearGradient(0, 0, w * 0.4f, h,
                baseColors,
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        built = true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (!built || w <= 0 || h <= 0) {
            return;
        }
        canvas.drawRect(0, 0, w, h, base);

        blobAt(canvas, w * 0.14f, h * 0.10f, w * 0.62f, blobColors[0]);
        blobAt(canvas, w * 0.92f, h * 0.26f, w * 0.58f, blobColors[1]);
        blobAt(canvas, w * 0.30f, h * 0.62f, w * 0.70f, blobColors[2]);
        blobAt(canvas, w * 0.86f, h * 0.90f, w * 0.62f, blobColors[3]);
    }

    private void blobAt(Canvas canvas, float cx, float cy, float radius, int color) {
        int core = (color & 0x00FFFFFF) | (blobAlpha << 24);
        int edge = (color & 0x00FFFFFF);                // 全透明
        blob.setShader(new RadialGradient(cx, cy, radius,
                new int[]{core, core, edge},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, blob);
    }
}
