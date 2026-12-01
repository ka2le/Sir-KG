"""Blue Sir Knote medal, round 5 (fresh start from the liked round-2 version).
Layers: torso (pecs, big abs, obliques) -> ribbon from the top edge (around the neck)
-> medal -> jacket + lapels -> bowtie on top (ribbon passes behind it).
"""
import os, sys
OUT = os.path.join(os.path.dirname(__file__), "svg5")
os.makedirs(OUT, exist_ok=True)

D, LAP, BLUE, SHADE, LINE, PALE = "#0E131B", "#26303F", "#8CC4FF", "#6CA8F0", "#3D6FB8", "#EAF3FF"
TIP, K = 720, 5.12
ABS = "#5F9CEB"

def dumbbell(cx, cy, s, fill, outline=None, ow=0):
    parts = [(cx - s, cy - s*0.11, 2*s, s*0.22, s*0.08),
             (cx - s*1.08, cy - s*0.32, s*0.2, s*0.64, s*0.07), (cx + s*0.88, cy - s*0.32, s*0.2, s*0.64, s*0.07),
             (cx - s*0.86, cy - s*0.52, s*0.30, s*1.04, s*0.1), (cx + s*0.56, cy - s*0.52, s*0.30, s*1.04, s*0.1)]
    r = lambda c, extra="": "".join(f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" rx="{rr:.1f}" fill="{c}"{extra}/>' for x, y, w, h, rr in parts)
    return (r(outline, f' stroke="{outline}" stroke-width="{ow*2}" stroke-linejoin="round"') if outline else "") + r(fill)

def torso(abs_top=300, obliques=False):
    b = f'<rect width="512" height="512" fill="{BLUE}"/>'
    for s in (-1, 1):
        x0 = 256 + s*4
        b += (f'<path fill="{SHADE}" d="M{x0},100 C{256+s*70},84 {256+s*160},90 {256+s*270},122 '
              f'L{256+s*270},232 C{256+s*170},264 {256+s*90},268 {x0},252 Z"/>')
        b += (f'<path fill="none" stroke="{LINE}" stroke-width="6" stroke-linecap="round" '
              f'd="M{256+s*270},232 C{256+s*170},264 {256+s*90},268 {x0},252"/>')
        if obliques:
            b += (f'<path fill="none" stroke="{LINE}" stroke-width="6" stroke-linecap="round" '
                  f'd="M{256+s*112},{abs_top-6} C{256+s*100},{abs_top+50} {256+s*92},{abs_top+110} {256+s*88},{abs_top+180}"/>')
    rows = [(abs_top, 86, 74), (abs_top + 82, 78, 70)]
    for y, w, h in rows:
        for s in (-1, 1):
            x = 262 if s > 0 else 250 - w
            b += f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="26" fill="{ABS}"/>'
    return b

def jacket():
    j = f'<path fill="{D}" fill-rule="evenodd" d="M-20,-20H532V532H-20Z M{4*K},-1 L256,{TIP} L{96*K},-1Z"/>'
    j += f'<path fill="{LAP}" d="M{-6*K},-1H{4*K}L256,{TIP}H{44*K}L{-6*K},{28*K}Z"/>'
    j += f'<path fill="{LAP}" d="M{106*K},-1H{96*K}L256,{TIP}H{56*K}L{106*K},{28*K}Z"/>'
    return j

def bowtie(kk, cy):
    ox, oy = 256 - 50*kk, cy - 29*kk
    P = lambda x, y: f"{ox+x*kk:.1f},{oy+y*kk:.1f}"
    o = f' stroke="{BLUE}" stroke-width="{1.4*kk:.1f}" stroke-linejoin="round"'
    return (f'<path fill="{D}"{o} d="M{P(46.5,29)} L{P(31,18)} Q{P(27,16)} {P(27,20)} V{oy+38*kk:.1f} Q{P(27,42)} {P(31,40)}Z"/>'
            f'<path fill="{D}"{o} d="M{P(53.5,29)} L{P(69,18)} Q{P(73,16)} {P(73,20)} V{oy+38*kk:.1f} Q{P(73,42)} {P(69,40)}Z"/>'
            f'<rect x="{ox+43.5*kk:.1f}" y="{oy+21.5*kk:.1f}" width="{13*kk:.1f}" height="{15*kk:.1f}" rx="{3.5*kk:.1f}" fill="{D}" stroke="{BLUE}" stroke-width="{1.4*kk:.1f}"/>')

def straps(top_in, top_out, bot_in, bot_out, bot_y, stripe=False):
    out = ""
    for s in (-1, 1):
        out += f'<path fill="{D}" d="M{256+s*top_in},-2 L{256+s*top_out},-2 L{256+s*bot_out},{bot_y} L{256+s*bot_in},{bot_y}Z"/>'
        if stripe:
            tm, bm = (top_in+top_out)/2, (bot_in+bot_out)/2
            out += f'<path fill="{LAP}" d="M{256+s*(tm-6)},-2 L{256+s*(tm+6)},-2 L{256+s*(bm+4)},{bot_y} L{256+s*(bm-4)},{bot_y}Z"/>'
    return out

def medal(cy, r, rings):
    m = f'<circle cx="256" cy="{cy}" r="{r}" fill="{PALE}" stroke="{D}" stroke-width="7"/>'
    if rings == 2:
        return m + f'<circle cx="256" cy="{cy}" r="{r-16}" fill="none" stroke="{D}" stroke-width="6"/>' + dumbbell(256, cy, r*0.45, D)
    return m + dumbbell(256, cy, r*0.56, D)

def save(name, body):
    open(os.path.join(OUT, name + ".svg"), "w").write(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">{body}</svg>')

MC, MR = 224, 56          # medal centre / radius
def tux(name, band="normal", pend="medal2", bow=2.8):
    b = torso()
    top = MC - MR + 14
    if pend == "charm":
        b += "".join(f'<path stroke="{D}" stroke-width="9" stroke-linecap="round" d="M{256+s*86},-6 L{256+s*6},190"/>' for s in (-1, 1))
        b += f'<circle cx="256" cy="196" r="11" fill="none" stroke="{D}" stroke-width="7"/>'
        b += f'<path stroke="{D}" stroke-width="7" d="M256,207 V216"/>'
        b += dumbbell(256, 246, 60, PALE, D, 5)
    else:
        if band == "wide":
            b += straps(52, 124, 2, 46, top, stripe=True)
        elif band == "wider":
            b += straps(60, 140, 2, 50, top, stripe=True)
        else:
            b += straps(70, 100, 4, 30, top)
        b += medal(MC, MR, 2 if pend == "medal2" else 1)
    b += jacket() + bowtie(bow, 18 + 13*bow)
    save(name, b)

tux("training-B1-base")                                        # the liked version, cleaned up
tux("training-B2-charm", pend="charm")                         # dumbbell charm on a cord
tux("training-B3-wide-band", band="wide")                      # wider ribbon
tux("training-B4-single-ring", pend="medal1")                  # no inner circle
tux("training-B5-big-bow", band="wide", bow=3.6)               # bigger bow + wider band
tux("training-B6-combo", band="wider", pend="medal1", bow=3.6) # bigger bow + widest band + single ring

# B7: no tux, black wide ribbon over the muscles makes the V
b = torso(abs_top=326, obliques=True)
for s in (-1, 1):
    b += f'<path fill="{D}" d="M{256+s*236},-2 L{256+s*110},-2 L{256-s*10},244 L{256+s*66},244Z"/>'
    b += f'<path fill="{LAP}" d="M{256+s*178},-2 L{256+s*166},-2 L{256+s*22},244 L{256+s*34},244Z"/>'
b += medal(244, 66, 1)
save("training-B7-ribbon-only", b)
