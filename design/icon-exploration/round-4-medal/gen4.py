"""Blue Sir Knote medal, round 4: rebuilt for clean layering.
Order: torso -> ribbon -> medal -> jacket/lapels -> bowtie (always on top).
Ribbon starts hidden under the bowtie, never crosses it. Two rows of abs only.
"""
import os
OUT = os.path.join(os.path.dirname(__file__), "svg4")
os.makedirs(OUT, exist_ok=True)

D, LAP, BLUE, SHADE, LINE, PALE = "#0E131B", "#26303F", "#8CC4FF", "#6FA9F0", "#3F72BC", "#EAF3FF"
TIP, K = 640, 5.12
hw = lambda y: 236 * (1 - y / TIP)

def dumbbell(cx, cy, s, fill, outline=None, ow=0):
    parts = [(cx - s, cy - s*0.11, 2*s, s*0.22, s*0.08),
             (cx - s*1.08, cy - s*0.32, s*0.2, s*0.64, s*0.07), (cx + s*0.88, cy - s*0.32, s*0.2, s*0.64, s*0.07),
             (cx - s*0.86, cy - s*0.52, s*0.30, s*1.04, s*0.1), (cx + s*0.56, cy - s*0.52, s*0.30, s*1.04, s*0.1)]
    r = lambda c, extra="": "".join(f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" rx="{rr:.1f}" fill="{c}"{extra}/>' for x, y, w, h, rr in parts)
    return (r(outline, f' stroke="{outline}" stroke-width="{ow*2}" stroke-linejoin="round"') if outline else "") + r(fill)

def torso(tux=True, abs_top=352):
    b = f'<rect width="512" height="512" fill="{BLUE}"/>'
    # pecs: top edge runs up under the collar/lapels (never visible); only the lower curve shows
    for s in (-1, 1):
        x0 = 256
        b += (f'<path fill="{SHADE}" d="M{x0},-10 L{256+s*300},-10 L{256+s*300},150 '
              f'C{256+s*220},214 {256+s*130},262 {x0},252 Z"/>')
        b += (f'<path fill="none" stroke="{LINE}" stroke-width="6" stroke-linecap="round" '
              f'd="M{256+s*300},150 C{256+s*220},214 {256+s*120},256 {256+s*36},250"/>')
    # two rows of abs, soft and small
    for i, y in enumerate((abs_top, abs_top + 54)):
        w = 46 - i*4
        for s in (-1, 1):
            x = 261 if s > 0 else 251 - w
            b += f'<rect x="{x}" y="{y}" width="{w}" height="46" rx="17" fill="{SHADE}"/>'
    if not tux:   # bare torso: obliques frame the waist
        for s in (-1, 1):
            b += (f'<path fill="none" stroke="{LINE}" stroke-width="6" stroke-linecap="round" '
                  f'd="M{256+s*176},330 C{256+s*150},380 {256+s*140},440 {256+s*136},520"/>')
    return b

def jacket():
    j = f'<path fill="{D}" fill-rule="evenodd" d="M-20,-20H532V532H-20Z M{4*K},-1 L256,{TIP} L{96*K},-1Z"/>'
    j += f'<path fill="{LAP}" d="M{-6*K},-1H{4*K}L256,{TIP}H{44*K}L{-6*K},{28*K}Z"/>'
    j += f'<path fill="{LAP}" d="M{106*K},-1H{96*K}L256,{TIP}H{56*K}L{106*K},{28*K}Z"/>'
    return j

def bowtie(kk, cy):
    ox, oy = 256 - 50*kk, cy - 29*kk
    P = lambda x, y: f"{ox+x*kk:.1f},{oy+y*kk:.1f}"
    o = f' stroke="{BLUE}" stroke-width="{1.6*kk:.1f}" stroke-linejoin="round"'
    return (f'<path fill="{D}"{o} d="M{P(46.5,29)} L{P(31,18)} Q{P(27,16)} {P(27,20)} V{oy+38*kk:.1f} Q{P(27,42)} {P(31,40)}Z"/>'
            f'<path fill="{D}"{o} d="M{P(53.5,29)} L{P(69,18)} Q{P(73,16)} {P(73,20)} V{oy+38*kk:.1f} Q{P(73,42)} {P(69,40)}Z"/>'
            f'<rect x="{ox+43.5*kk:.1f}" y="{oy+21.5*kk:.1f}" width="{13*kk:.1f}" height="{15*kk:.1f}" rx="{3.5*kk:.1f}" fill="{D}" stroke="{BLUE}" stroke-width="{1.6*kk:.1f}"/>')

def straps(top_y, bot_y, top_in, top_out, bot_in, bot_out, stripe=False):
    s_ = ""
    for s in (-1, 1):
        s_ += f'<path fill="{D}" d="M{256+s*top_in},{top_y} L{256+s*top_out},{top_y} L{256+s*bot_out},{bot_y} L{256+s*bot_in},{bot_y}Z"/>'
        if stripe:
            tm, bm = (top_in + top_out) / 2, (bot_in + bot_out) / 2
            s_ += f'<path fill="{PALE}" d="M{256+s*(tm-4)},{top_y} L{256+s*(tm+4)},{top_y} L{256+s*(bm+3)},{bot_y} L{256+s*(bm-3)},{bot_y}Z"/>'
    return s_

def medal(cy, r, rings=1):
    m = f'<circle cx="256" cy="{cy}" r="{r}" fill="{PALE}" stroke="{D}" stroke-width="7"/>'
    if rings == 2:
        m += f'<circle cx="256" cy="{cy}" r="{r-15}" fill="none" stroke="{D}" stroke-width="6"/>' + dumbbell(256, cy, r*0.46, D)
    else:
        m += dumbbell(256, cy, r*0.56, D)
    return m

def save(name, body):
    open(os.path.join(OUT, name + ".svg"), "w").write(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">{body}</svg>')

BOW, BIGBOW = 3.2, 4.0

def tux(name, band="normal", pend="medal1", bow=BOW):
    by = 30 + 13 * bow          # bowtie centre: top of the wings stays ~30px from the edge
    mc = 268 if bow == BOW else 282
    b = torso()
    if pend == "charm":
        b += "".join(f'<path stroke="{D}" stroke-width="9" stroke-linecap="round" d="M{256+s*30},{by} L{256+s*5},236"/>' for s in (-1, 1))
        b += f'<circle cx="256" cy="242" r="11" fill="none" stroke="{D}" stroke-width="7"/>'
        b += f'<path stroke="{D}" stroke-width="7" d="M256,253 V266"/>'
        b += dumbbell(256, 300, 62, PALE, D, 5)
    else:
        r = 62
        if band == "wide":
            b += straps(by, mc - r + 14, 20, 66 if bow == BOW else 86, 3, 50, stripe=True)
        elif band == "big":
            b += straps(by, mc - r + 14, 24, 84, 3, 42)
        else:
            b += straps(by, mc - r + 14, 30, 66, 4, 30)
        b += medal(mc, r, 2 if pend == "medal2" else 1)
    b += jacket() + bowtie(bow, by)
    save(name, b)

tux("training-R1-clean")                                     # single ring, normal band, bigger base bowtie
tux("training-R2-charm", pend="charm")                       # dumbbell charm on a cord
tux("training-R3-wide-band", band="wide")                    # wide black ribbon with pale stripe
tux("training-R4-double-ring", pend="medal2")                # the original double-ring medal, for comparison
tux("training-R5-big-bow", band="big", bow=BIGBOW)           # larger bowtie + wider band
tux("training-R6-combo", band="wide", bow=BIGBOW)            # big bow + wide striped band + single ring

# R7: no tux. Bare torso, wide black ribbon forms the V, crossing hidden behind the medal
b = torso(tux=False, abs_top=392)
for s in (-1, 1):
    b += f'<path fill="{D}" d="M{256+s*236},-2 L{256+s*108},-2 L{256-s*14},262 L{256+s*62},262Z"/>'
    b += f'<path fill="{LAP}" d="M{256+s*176},-2 L{256+s*164},-2 L{256+s*18},262 L{256+s*30},262Z"/>'
b += medal(296, 76)
save("training-R7-ribbon-only", b)
print(sorted(os.listdir(OUT)))
