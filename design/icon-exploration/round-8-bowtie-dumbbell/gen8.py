"""Round 8: bowtie x dumbbell — eight different takes. Sir Kg palette."""
import os, math
OUT = os.path.join(os.path.dirname(__file__), "svg8"); os.makedirs(OUT, exist_ok=True)
D, LAP, BLUE, SHADE, LINE, PALE = "#0E131B", "#26303F", "#8CC4FF", "#6CA8F0", "#3D6FB8", "#EAF3FF"

def rr(x, y, w, h, r, fill, extra=""):
    return f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" rx="{r:.1f}" fill="{fill}"{extra}/>'
def save(n, body, bg):
    open(os.path.join(OUT, n + ".svg"), "w").write(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><rect width="512" height="512" fill="{bg}"/>{body}</svg>')
def knurl(cx, cy, w, h, color, n=3):
    return "".join(f'<path stroke="{color}" stroke-width="5" stroke-linecap="round" d="M{cx-w/2+(i+1)*w/(n+1):.1f},{cy-h/2+12} V{cy+h/2-12}"/>' for i in range(n))
def sk_wings(kk, cx, cy, fill, extra=""):
    """Sir Knote bowtie wings (no knot), scaled by kk around (cx, cy)."""
    ox, oy = cx - 50*kk, cy - 29*kk
    P = lambda x, y: f"{ox+x*kk:.1f},{oy+y*kk:.1f}"
    return (f'<path fill="{fill}"{extra} d="M{P(46.5,29)} L{P(31,18)} Q{P(27,16)} {P(27,20)} V{oy+38*kk:.1f} Q{P(27,42)} {P(31,40)}Z"/>'
            f'<path fill="{fill}"{extra} d="M{P(53.5,29)} L{P(69,18)} Q{P(73,16)} {P(73,20)} V{oy+38*kk:.1f} Q{P(73,42)} {P(69,40)}Z"/>')

# E1 Plate stack: plates grow outward so the dumbbell's silhouette *is* a bowtie
b = rr(70, 245, 372, 22, 8, LINE)
for i, h in enumerate((100, 150, 200, 250)):
    for s in (-1, 1):
        x = 256 + s*(32 + i*36) - (30 if s < 0 else 0)
        b += rr(x, 256 - h/2, 30, h, 11, BLUE if i % 2 == 0 else SHADE)
b += rr(228, 220, 56, 72, 16, PALE) + knurl(256, 256, 56, 72, LINE)
save("bowtie-E1-plate-stack", b, D)

# E2 Fabric bow pinched by a vertical dumbbell knot
k2 = 5.6
b = sk_wings(k2, 256, 256, BLUE)
for s_ in (-1, 1):
    b += f'<path fill="none" stroke="{LINE}" stroke-width="8" stroke-linecap="round" d="M{256+s_*50},244 Q{256+s_*90},236 {256+s_*118},204"/>'
    b += f'<path fill="none" stroke="{LINE}" stroke-width="8" stroke-linecap="round" d="M{256+s_*50},268 Q{256+s_*90},276 {256+s_*118},308"/>'
b += rr(242, 196, 28, 120, 10, PALE)
b += rr(206, 176, 100, 30, 12, PALE) + rr(206, 306, 100, 30, 12, PALE)
b += rr(222, 160, 68, 22, 9, PALE) + rr(222, 330, 68, 22, 9, PALE)
save("bowtie-E2-dumbbell-knot", b, D)

# E3 Round plates as the wings, flaring outward
b = rr(150, 244, 212, 24, 10, D)
for s in (-1, 1):
    cx = 256 + s*118
    t = f' transform="rotate({s*-10} {cx} 256)"'
    b += f'<ellipse cx="{cx}" cy="256" rx="74" ry="112" fill="{D}"{t}/>'
    b += f'<ellipse cx="{cx}" cy="256" rx="52" ry="84" fill="none" stroke="{LAP}" stroke-width="10"{t}/>'
    b += f'<ellipse cx="{cx}" cy="256" rx="13" ry="20" fill="{BLUE}"{t}/>'
b += rr(230, 218, 52, 76, 16, PALE) + knurl(256, 256, 52, 76, LINE)
save("bowtie-E3-round-plates", b, BLUE)

# E4 Dressed dumbbell: a big dumbbell wearing a small bowtie on the grip
b = rr(120, 236, 272, 40, 14, PALE)
for s in (-1, 1):
    b += rr(256 + s*150 - 27, 140, 54, 232, 20, PALE)
    b += rr(256 + s*196 - 18, 180, 36, 152, 14, PALE)
    b += rr(256 + s*112 - 10, 216, 20, 80, 7, PALE)
b += sk_wings(3.6, 256, 256, BLUE)
b += rr(256 - 6.5*3.6, 256 - 7.5*3.6, 13*3.6, 15*3.6, 12, BLUE, f' stroke="{LINE}" stroke-width="6"')
save("bowtie-E4-dressed-dumbbell", b, D)

# E5 One line: bowtie outline with plates drawn inside the wings
LN = f'fill="none" stroke="{PALE}" stroke-width="14" stroke-linecap="round" stroke-linejoin="round"'
b = ""
for s in (-1, 1):
    b += f'<path {LN} d="M{256+s*30},236 L{256+s*144},168 Q{256+s*160},160 {256+s*160},178 V334 Q{256+s*160},352 {256+s*144},344 L{256+s*30},276"/>'
    for x in (100, 70):
        top = 236 + (168 - 236) * (x - 30) / (144 - 30)
        bot = 276 + (344 - 276) * (x - 30) / (144 - 30)
        b += f'<path {LN} d="M{256+s*x},{top+22:.0f} V{bot-22:.0f}"/>'
b += f'<rect x="226" y="222" width="60" height="68" rx="18" {LN}/>'
save("bowtie-E5-one-line", b, D)

# E6 Hex dumbbell heads, seen end-on, as the wings
def hexagon(cx, cy, R):
    return " ".join(f"{cx+R*math.cos(math.radians(a)):.1f},{cy+R*math.sin(math.radians(a)):.1f}" for a in range(0, 360, 60))
b = rr(150, 240, 212, 32, 10, PALE)
for s in (-1, 1):
    cx = 256 + s*124
    b += f'<polygon points="{hexagon(cx, 256, 104)}" fill="{BLUE}" stroke="{BLUE}" stroke-width="14" stroke-linejoin="round"/>'
    b += f'<polygon points="{hexagon(cx, 256, 66)}" fill="{SHADE}" stroke="{SHADE}" stroke-width="10" stroke-linejoin="round"/>'
b += rr(228, 216, 56, 80, 16, PALE) + knurl(256, 256, 56, 80, LINE)
save("bowtie-E6-hex-heads", b, D)

# E7 Negative space: solid Sir Knote bowtie with the dumbbell cut out of it
b = sk_wings(6.5, 256, 256, D)
b += rr(80, 247, 352, 18, 9, BLUE)
for s in (-1, 1):
    for dx, h in ((92, 70), (126, 100)):
        b += rr(256 + s*dx - 11, 256 - h/2, 22, h, 11, BLUE)
k = 6.5
b += rr(256 - 6.5*k, 256 - 7.5*k, 13*k, 15*k, 3.5*k, D, f' stroke="{BLUE}" stroke-width="{1.6*k:.1f}"')
save("bowtie-E7-negative-space", b, BLUE)

# E8 Sir Knote bowtie whose wing tips end in weight plates
b = sk_wings(4.0, 256, 248, D)
for s in (-1, 1):
    b += rr(256 + s*96 - (0 if s > 0 else 34), 150, 34, 196, 12, D, f' stroke="{BLUE}" stroke-width="8"')
    b += rr(256 + s*134 - (0 if s > 0 else 24), 186, 24, 124, 10, D, f' stroke="{BLUE}" stroke-width="8"')
k = 4.0
b += rr(256 - 6.5*k, 248 - 7.5*k, 13*k, 15*k, 3.5*k, D, f' stroke="{BLUE}" stroke-width="{1.6*k:.1f}"')
save("bowtie-E8-plate-tips", b, BLUE)
print(sorted(os.listdir(OUT)))
