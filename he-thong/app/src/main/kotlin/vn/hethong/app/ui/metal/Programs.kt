package vn.hethong.app.ui.metal

/**
 * Các đoạn chương trình tô từng điểm ảnh, chạy trên chip đồ họa (Android 13 trở lên).
 * Mỗi điểm tự tính hướng mặt kim loại, vết xước và mép vát rồi mới tính ánh sáng, nên vệt sáng
 * chạy đúng như trên thép thật khi nghiêng máy. Máy đời cũ dùng cách vẽ thay thế trong Fallback.kt.
 */
internal object Programs {
    private const val COMMON = """
uniform float2 uSize;
uniform float2 uOrigin;
uniform float uScreen;
uniform float2 uLight;
uniform float uDp;
uniform float uAmbient;   // độ sáng tối thiểu ở chỗ khuất đèn
uniform shader uNoise;

float3 toScreen(float3 c) {
    c = max(c, 0.0);
    c = c / (1.0 + max(c.r, max(c.g, c.b)) * 0.18);
    return pow(c, float3(0.4545));
}

// Độ lệch của tia sáng phản chiếu so với mắt nhìn, tính tại một điểm trên màn hình.
float3 halfway(float2 screen) {
    float3 p = float3(screen / uScreen, 0.0);
    float3 toEye = normalize(float3(0.5, 0.95, 2.4) - p);
    float3 toLamp = normalize(float3(0.5 + uLight.x * 1.1, 0.95 + uLight.y * 1.1, 1.25) - p);
    return normalize(toEye + toLamp);
}

float3 lampAt(float2 screen) {
    return normalize(float3(0.5 + uLight.x * 1.1, 0.95 + uLight.y * 1.1, 1.25) - float3(screen / uScreen, 0.0));
}

float roundBox(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}
"""

    /** Tấm thép xước ngang: nền máy, tấm nổi, hốc phay. */
    const val PLATE = COMMON + """
uniform float4 uBox;      // trái, trên, rộng, cao của tấm trong vùng vẽ
uniform float uRadius;
uniform float uBevel;
uniform float uLift;      // 1 nổi, -1 chìm, 0 phẳng không viền
uniform float3 uTint;
uniform float uGloss;
uniform float uStreak;
uniform float uShadow;    // độ đậm bóng đổ quanh tấm nổi
uniform float uDepth;     // chiều cao tấm hoặc chiều sâu hốc

half4 main(float2 xy) {
    float2 halfSize = uBox.zw * 0.5;
    float2 p = xy - uBox.xy - halfSize;
    float d = uLift == 0.0 ? -1000.0 : roundBox(p, halfSize, uRadius);
    float2 screen = uOrigin + xy;
    float3 lamp = lampAt(screen);
    float2 away = -normalize(lamp.xy + float2(0.0001));

    if (d > 0.6) {
        if (uLift <= 0.0) return half4(0.0);
        // Bóng đổ của tấm nổi: gần chân tấm đậm và gọn, xa thì nhạt và loe.
        float2 off = away * uDepth;
        float near = roundBox(p - off * 0.45, halfSize, uRadius);
        float far = roundBox(p - off * 1.5, halfSize, uRadius);
        float a = 0.62 * exp(-max(near, 0.0) / (uDepth * 0.45)) + 0.42 * exp(-max(far, 0.0) / (uDepth * 1.9));
        return half4(0.0, 0.0, 0.0, half(clamp(a, 0.0, 0.92) * uShadow));
    }

    // Vết xước: nhiễu kéo dài theo chiều ngang, ba cỡ.
    float2 g = screen / uDp;
    float s1 = float(uNoise.eval(float2(g.x * 0.16 + 11.0, g.y * 3.7)).r) - 0.5;
    float s2 = float(uNoise.eval(float2(g.x * 0.045 + 71.0, g.y * 1.31 + 31.0)).g) - 0.5;
    float s3 = float(uNoise.eval(float2(g.x * 0.42 + 5.0, g.y * 6.1 + 90.0)).b) - 0.5;
    float scratch = (s1 * 0.50 + s2 * 0.42 + s3 * 0.42) * uStreak;

    // Mép vát: mặt nghiêng đều, bo nhẹ ở hai mép để ánh sáng chuyển mềm.
    // Phần giữa tấm không có mép vát nên bỏ qua, đỡ việc cho chip đồ họa.
    float2 dir = float2(0.0);
    float slope = 0.0;
    if (uLift != 0.0 && d > -uBevel) {
        float e = 0.75;
        dir = float2(roundBox(p + float2(e, 0.0), halfSize, uRadius) - roundBox(p - float2(e, 0.0), halfSize, uRadius),
                     roundBox(p + float2(0.0, e), halfSize, uRadius) - roundBox(p - float2(0.0, e), halfSize, uRadius));
        dir = dir / max(length(dir), 0.0001);
        float t = clamp(-d / uBevel, 0.0, 1.0);
        slope = (1.0 - smoothstep(0.62, 1.0, t)) * uLift;
    }

    float3 h = halfway(screen);
    // Mặt phẳng xước: vệt sáng bị kéo dài theo chiều vuông góc với vết xước.
    float ax = 0.115 + 0.03 * s2;
    float ay = 0.60;
    float hx = h.x + scratch * 0.05;
    float band = exp(-(hx * hx) / (ax * ax) - (h.y * h.y) / (ay * ay));
    float sheen = exp(-(hx * hx) / 0.12 - (h.y * h.y) / 1.0);
    float face = band * 0.62 + sheen * 0.15;
    face *= 1.0 + scratch * 1.0;
    float3 c = uTint * (uAmbient + 0.05 * scratch) + (uTint * 0.80 + 0.028) * face * uGloss;

    if (slope != 0.0) {
        // Mép vát đánh bóng: phản chiếu đèn và nền phòng tối.
        float3 n = normalize(float3(dir * slope * 1.05, 1.0));
        float3 eye = float3(0.0, 0.0, 1.0);
        float3 r = reflect(-eye, n);
        float facing = dot(r, lamp);
        float glint = pow(clamp(facing, 0.0, 1.0), 9.0);
        float room = smoothstep(-0.55, 0.95, dot(normalize(r.xy + float2(0.0001)), normalize(lamp.xy)));
        float3 edge = uTint * (0.012 + 0.95 * room * room) + 0.030 * room * room * room + (uTint * 0.9 + 0.17) * glint * 1.9;
        edge *= 1.0 + scratch * 0.3;
        c = mix(c, edge, abs(slope));
    }
    if (uLift < 0.0) {
        // Hốc phay: thành hốc che đèn nên đáy có bóng đổ phía gần đèn.
        float2 off = away * uDepth;
        float cover = roundBox(p - off, halfSize - uBevel * 0.6, max(uRadius - uBevel * 0.6, 0.0));
        float shade = smoothstep(-uDepth * 1.6, uDepth * 0.7, cover);
        c *= mix(1.0, 0.13, shade * (1.0 - abs(slope) * 0.75));
        c *= 0.62;
    }
    float cover = uLift == 0.0 ? 1.0 : clamp(0.6 - d, 0.0, 1.0);
    c += (float(uNoise.eval(xy * 1.7 + 13.0).r) - 0.5) * 0.0035;
    float3 rgb = toScreen(c);
    return half4(half3(rgb * cover), half(cover));
}
"""

    /** Đĩa thép tiện tròn: vết dao là các vòng đồng tâm nên vệt sáng tụ thành hình nơ. */
    const val DISC = COMMON + """
uniform float2 uCenter;
uniform float uOuter;
uniform float uInner;
uniform float uBevel;
uniform float uLift;
uniform float3 uTint;
uniform float uGloss;
uniform float uStreak;
uniform float uTeeth;     // số khía nhám quanh vành, 0 = trơn

half4 main(float2 xy) {
    float2 p = xy - uCenter;
    float r = length(p);
    float d = uInner > 0.0 ? max(r - uOuter, uInner - r) : r - uOuter;
    if (d > 0.7) return half4(0.0);
    float2 dir = p / max(r, 0.001);
    float2 screen = uOrigin + xy;
    float3 lamp = lampAt(screen);

    float ring = r / uDp;
    float s1 = float(uNoise.eval(float2(ring * 3.1, 17.0)).r) - 0.5;
    float s2 = float(uNoise.eval(float2(ring * 1.05 + 40.0, 63.0)).g) - 0.5;
    float s3 = float(uNoise.eval(float2(ring * 6.7 + 9.0, 5.0 + dir.x * 2.0)).b) - 0.5;
    float scratch = (s1 * 0.6 + s2 * 0.85 + s3 * 0.4) * uStreak;

    // Phía nào là mép: trong hay ngoài.
    float outward = (uOuter - r) < (r - uInner) || uInner <= 0.0 ? 1.0 : -1.0;
    float t = clamp(-d / uBevel, 0.0, 1.0);
    float slope = (1.0 - smoothstep(0.58, 1.0, t)) * uLift * outward;

    // Đèn chiếu xiên vừa đủ để lúc nào cũng thấy vệt sáng hình nơ xoay quanh tâm.
    float2 hv = halfway(uOrigin + uCenter).xy;
    hv = hv / max(length(hv), 0.0001) * clamp(length(hv) * 1.5, 0.30, 0.55);
    float2 along = float2(-dir.y, dir.x);
    float ht = dot(hv, along) + scratch * 0.035;
    float side = dot(hv, dir);
    float at = 0.080 + 0.02 * s2;
    float bow = exp(-(ht * ht) / (at * at)) * (0.86 + 0.5 * side);
    float glow = exp(-(ht * ht) / 0.045) * (0.9 + 0.7 * side);
    float face = bow * 0.72 + glow * 0.20;
    face *= 1.0 + scratch * 1.1;
    float3 c = uTint * (uAmbient + 0.05 * scratch) + (uTint * 0.84 + 0.030) * face * uGloss;

    float3 n = normalize(float3(dir * slope * 1.05, 1.0));
    if (uTeeth > 0.0) {
        // Khía nhám quanh vành: sườn mỗi răng nghiêng về hai phía.
        float a = atan(p.y, p.x) * uTeeth / 6.2831853;
        float w = fract(a) - 0.5;
        float tooth = clamp(w * 3.4, -1.0, 1.0) * (1.0 - smoothstep(0.40, 0.5, abs(w)));
        n = normalize(float3(along * tooth * 0.95 + dir * slope * 1.05, 1.0));
        slope = 1.0;
    }
    float3 rr = reflect(float3(0.0, 0.0, -1.0), n);
    float glint = pow(clamp(dot(rr, lamp), 0.0, 1.0), 9.0);
    float room = smoothstep(-0.55, 0.95, dot(normalize(rr.xy + float2(0.0001)), normalize(lamp.xy)));
    float3 edge = uTint * (0.012 + 0.80 * room * room) + (uTint * 0.9 + 0.17) * glint * 1.7;
    c = mix(c, edge, abs(slope));
    float cover = clamp(0.7 - d, 0.0, 1.0);
    c += (float(uNoise.eval(xy * 1.7 + 13.0).r) - 0.5) * 0.0035;
    float3 rgb = toScreen(c);
    return half4(half3(rgb * cover), half(cover));
}
"""
}
