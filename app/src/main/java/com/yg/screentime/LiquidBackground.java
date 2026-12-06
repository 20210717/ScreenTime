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
    private boolean built;

    LiquidBackground(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            return;
        }
        base.setShader(new LinearGradient(0, 0, w * 0.4f, h,
                new int[]{0xFFEDF2FF, 0xFFF6F0FF, 0xFFEFFCFA},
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

        blobAt(canvas, w * 0.14f, h * 0.10f, w * 0.62f, 0xFF9EC5FF);
        blobAt(canvas, w * 0.92f, h * 0.26f, w * 0.58f, 0xFFC9B6FF);
        blobAt(canvas, w * 0.30f, h * 0.62f, w * 0.70f, 0xFFA9EFD8);
        blobAt(canvas, w * 0.86f, h * 0.90f, w * 0.62f, 0xFFF8C6E0);
    }

    private void blobAt(Canvas canvas, float cx, float cy, float radius, int color) {
        int core = (color & 0x00FFFFFF) | 0x3D000000;   // ~24% alpha
        int edge = (color & 0x00FFFFFF);                // 全透明
        blob.setShader(new RadialGradient(cx, cy, radius,
                new int[]{core, core, edge},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, blob);
    }
}
