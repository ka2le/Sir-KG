"""Round 9: Sir Knote's bowtie, knot stretched into a dumbbell grip.
Wings keep Sir Knote's outer shape and size; they get a short flat inner edge (h_in) where
they meet the knot. The knot is W wide and only slightly taller than that edge (h_in + delta).
All in Sir Knote's 100-unit space, scaled by K (constant, so only the knot changes between variants)."""
import os
OUT = os.path.join(os.path.dirname(__file__), "svg9"); os.makedirs(OUT, exist_ok=True)
D, BLUE, MINT = "#0E131B", "#8CC4FF", "#90EFAC"
K = 5.6          # px per Sir Knote unit (wings identical in every variant)
L = 17.5         # wing length from the knot edge to the outer edge (Sir Knote: 43.5 -> 27 = 16.5 + rounding)

def bow(W, h_in, delta, bg, knurl=0, sk_original=False):
    cx, cy = 256 / K, 256 / K
    out = []
    if sk_original:   # exact Sir Knote bowtie, for reference
        ox, oy = cx - 50, cy - 29
        P = lambda x, y: f"{(ox+x)*K:.1f},{(oy+y)*K:.1f}"
        out.append(f'<path fill="{D}" d="M{P(46.5,29)} L{P(31,18)} Q{P(27,16)} {P(27,20)} V{(oy+38)*K:.1f} Q{P(27,42)} {P(31,40)}Z"/>')
        out.append(f'<path fill="{D}" d="M{P(53.5,29)} L{P(69,18)} Q{P(73,16)} {P(73,20)} V{(oy+38)*K:.1f} Q{P(73,42)} {P(69,40)}Z"/>')
        out.append(f'<rect x="{(ox+43.5)*K:.1f}" y="{(oy+21.5)*K:.1f}" width="{13*K:.1f}" height="{15*K:.1f}" rx="{3.5*K:.1f}" fill="{D}" stroke="{bg}" stroke-width="{2*K:.1f}"/>')
        return "".join(out)
    for s in (-1, 1):
        jx = cx + s * W / 2              # where the wing meets the knot
        ex = jx - s * 1.5                # wing runs a little under the knot (no seam)
        ox = jx + s * L                  # outer edge
        f = lambda x, y: f"{x*K:.1f},{y*K:.1f}"
        out.append(f'<path fill="{D}" d="M{f(ex, cy - h_in/2)} L{f(ox - s*4, cy - 11)} Q{f(ox, cy - 13)} {f(ox, cy - 9)} '
                   f'V{(cy + 9)*K:.1f} Q{f(ox, cy + 13)} {f(ox - s*4, cy + 11)} L{f(ex, cy + h_in/2)}Z"/>')
    kh = h_in + delta
    r = min(3.0, kh / 2)
    out.append(f'<rect x="{(cx - W/2)*K:.1f}" y="{(cy - kh/2)*K:.1f}" width="{W*K:.1f}" height="{kh*K:.1f}" rx="{r*K:.1f}" '
               f'fill="{D}" stroke="{bg}" stroke-width="{2*K:.1f}"/>')
    for i in range(knurl):
        x = cx - W/2 + W * (i + 1) / (knurl + 1)
        out.append(f'<path stroke="{bg}" stroke-width="{1.2*K:.1f}" stroke-linecap="round" d="M{x*K:.1f},{(cy - kh/2 + 2.2)*K:.1f} V{(cy + kh/2 - 2.2)*K:.1f}"/>')
    return "".join(out)

def save(name, body, bg):
    open(os.path.join(OUT, name + ".svg"), "w").write(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><rect width="512" height="512" fill="{bg}"/>{body}</svg>')

save("bow-F0-sir-knote-original", bow(0, 0, 0, BLUE, sk_original=True), BLUE)
save("bow-F1-knot-20",           bow(20, 6, 4, BLUE), BLUE)          # a little wider
save("bow-F2-knot-28",           bow(28, 6, 4, BLUE), BLUE)          # medium
save("bow-F3-knot-36",           bow(36, 6, 4, BLUE), BLUE)          # long grip
save("bow-F4-knot-28-chunky",    bow(28, 10, 4, BLUE), BLUE)         # taller junction + knot
save("bow-F5-knot-28-slim",      bow(28, 4, 3, BLUE), BLUE)          # thin bar
save("bow-F6-knot-28-knurled",   bow(28, 8, 5, BLUE, knurl=4), BLUE) # grip lines
print(sorted(os.listdir(OUT)))
