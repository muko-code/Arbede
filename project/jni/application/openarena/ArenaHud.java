package com.mukocode.arbede;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import static com.mukocode.arbede.ControlConfig.*;

/** Unit-circle symbols, constructed once per surface. */
final class ArenaHud {
    private static final int INK = 0xff10151c, STEEL = 0xffc3ced5;
    private static final int WHITE = 0xfff2f3ec, COPPER = 0xffff834d;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path jump = new Path(), crouch = new Path(), weapon = new Path();
    private final Path chart = new Path();

    ArenaHud() {
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);

        jump.moveTo(-.41f, -.04f);
        jump.lineTo(0, -.48f);
        jump.lineTo(.41f, -.04f);
        jump.moveTo(0, -.45f);
        jump.lineTo(0, .25f);
        jump.moveTo(-.31f, .48f);
        jump.lineTo(.31f, .48f);

        // Bent knee, planted foot and arms of a crouching player.
        crouch.moveTo(-.49f, .43f);
        crouch.lineTo(-.18f, .43f);
        crouch.lineTo(-.29f, .08f);
        crouch.lineTo(.01f, -.26f);
        crouch.lineTo(.21f, -.06f);
        crouch.lineTo(.5f, -.13f);
        crouch.moveTo(-.29f, .08f);
        crouch.lineTo(.21f, .11f);
        crouch.lineTo(.31f, .43f);
        crouch.lineTo(.47f, .43f);

        weapon.moveTo(-.47f, -.24f);
        weapon.lineTo(.37f, -.24f);
        weapon.lineTo(.37f, -.43f);
        weapon.lineTo(.62f, -.18f);
        weapon.lineTo(.37f, .07f);
        weapon.lineTo(.37f, -.08f);
        weapon.lineTo(-.47f, -.08f);
        weapon.close();
        weapon.moveTo(-.47f, .09f);
        weapon.lineTo(.25f, .09f);
        weapon.lineTo(.25f, .24f);
        weapon.lineTo(-.12f, .24f);
        weapon.lineTo(-.23f, .48f);
        weapon.lineTo(-.44f, .48f);
        weapon.lineTo(-.35f, .24f);
        weapon.lineTo(-.47f, .24f);
        weapon.close();

        chart.addRect(-.48f, -.11f, -.24f, .4f, Path.Direction.CW);
        chart.addRect(-.12f, -.48f, .12f, .4f, Path.Direction.CW);
        chart.addRect(.24f, -.27f, .48f, .4f, Path.Direction.CW);
    }

    private void fill(int color, float alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setAlpha(Math.round(255 * alpha));
    }

    private void stroke(int color, float alpha, float width) {
        fill(color, alpha);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
    }

    private void ticks(Canvas c, float inner, float outer) {
        c.drawLine(-outer, 0, -inner, 0, paint);
        c.drawLine(inner, 0, outer, 0, paint);
        c.drawLine(0, -outer, 0, -inner, paint);
        c.drawLine(0, inner, 0, outer, paint);
    }

    void draw(Canvas c, TouchAxes a) {
        for (int order = STICK; order >= -1; order--) {
            int i = order < 0 ? GEAR : order;
            if (i == LEFT_FIRE && !a.config.leftFireEnabled) continue;
            float radius = a.radius[i];
            if (radius <= 0) continue;
            float opacity = a.config.slots[i].opacity;
            boolean held = a.pressed(i);
            c.save();
            c.translate(a.x[i], a.y[i]);
            c.scale(radius, radius);
            fill(INK, opacity * (held ? .81f : .54f));
            c.drawCircle(0, 0, 1, paint);
            if (i == STICK) {
                stick(c, a, held, opacity);
            } else {
                stroke(held ? COPPER : STEEL, opacity * (held ? 1 : .74f), held ? .065f : .042f);
                c.drawCircle(0, 0, .975f, paint);
                if (held) {
                    fill(COPPER, opacity * .26f);
                    c.drawCircle(0, 0, .88f, paint);
                    c.scale(.91f, .91f);
                }
                icon(c, i, opacity);
            }
            c.restore();
        }
    }

    private void stick(Canvas c, TouchAxes a, boolean held, float opacity) {
        stroke(STEEL, opacity * .73f, .023f);
        for (int i = 0; i < 4; i++)
            c.drawArc(-.98f, -.98f, .98f, .98f, 6 + 90 * i, 78, false, paint);
        stroke(WHITE, opacity, .042f);
        ticks(c, .81f, .99f);
        float x = a.moveX * .62f, y = -a.moveY * .62f;
        if (held) {
            stroke(COPPER, opacity * .42f, .12f);
            c.drawLine(0, 0, x, y, paint);
            if (x != 0 || y != 0) {
                stroke(COPPER, opacity, .052f);
                float angle = (float)Math.toDegrees(Math.atan2(y, x));
                c.drawArc(-.94f, -.94f, .94f, .94f, angle - 30, 60, false, paint);
            }
        }
        fill(held ? STEEL : INK, opacity * .82f);
        c.drawCircle(x, y, .33f, paint);
        stroke(held ? COPPER : WHITE, opacity, held ? .048f : .027f);
        c.drawCircle(x, y, .34f, paint);
        fill(held ? INK : WHITE, opacity);
        c.drawCircle(x, y, .055f, paint);
    }

    private void icon(Canvas c, int id, float opacity) {
        fill(WHITE, opacity);
        switch (id) {
            case FIRE:
            case LEFT_FIRE:
                c.drawCircle(0, 0, .084f, paint);
                stroke(WHITE, opacity, .065f);
                c.drawCircle(0, 0, .45f, paint);
                ticks(c, .29f, .65f);
                break;
            case ZOOM:
                stroke(WHITE, opacity, .085f);
                c.drawCircle(0, 0, .51f, paint);
                ticks(c, .17f, .49f);
                break;
            case JUMP:
                stroke(WHITE, opacity, .115f);
                c.drawPath(jump, paint);
                break;
            case CROUCH:
                c.drawCircle(.16f, -.46f, .16f, paint);
                stroke(WHITE, opacity, .14f);
                c.drawPath(crouch, paint);
                break;
            case NEXT:
            case PREV:
                if (id == PREV) c.scale(-1, 1);
                c.drawPath(weapon, paint);
                break;
            case SCORES:
                c.drawPath(chart, paint);
                break;
            case GEAR:
                stroke(WHITE, opacity, .14f);
                c.drawCircle(0, 0, .4f, paint);
                ticks(c, .43f, .56f);
                c.rotate(45);
                ticks(c, .43f, .56f);
                break;
            case PAUSE:
                c.drawRect(-.36f, -.43f, -.105f, .43f, paint);
                c.drawRect(.105f, -.43f, .36f, .43f, paint);
                break;
        }
    }
}
