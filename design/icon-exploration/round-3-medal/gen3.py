import os
OUT = os.path.join(os.path.dirname(__file__), "svg3")
os.makedirs(OUT, exist_ok=True)

D, LAP, BLUE, SHADE, LINE, PALE, STRIPE = "#0E131B", "#26303F", "#8CC4FF", "#6CA8F0", "#3D6FB8", "#EAF3FF", "#3D6FB8"
TIP = 640
K = 5.12

def dumbbell(cx, cy, s, fill, stroke=None, sw=0):
    st = f' stroke="{stroke}" stroke-width="{sw}" stroke-linejoin="round"' if stroke else ""
    parts = [(cx - s, cy - s*0.11, 2*s, s*0.22, s*0.08),
             (cx - s*1.08, cy - s*0.32, s*0.2, s*0.64, s*0.07), (cx + s*0.88, cy - s*0.32, s*0.2, s*0.64, s*0.07),
             (cx - s*0.86, cy - s*0.52, s*0.30, s*1.04, s*0.1), (cx + s*0.56, cy - s*0.52, s*0.30, s*1.04, s*0.1)]
    out = ""
    if stroke:   # outline pass first so every piece reads as one charm
        out += "".join(f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" rx="{r:.1f}" fill="{stroke}" stroke="{stroke}" stroke-width="{sw*2}" stroke-linejoin="round"/>' for x, y, w, h, r in parts)
    out += "".join(f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" rx="{r:.1f}" fill="{fill}"/>' for x, y, w, h, r in parts)
    return out

def body():
    """Torso under the shirt: muscles run past the V and get covered by the jacket."""
    b = f'<rect width="512" height="512" fill="{BLUE}"/>'
    for s in (-1, 1):
        x0 = 256 + s*5
        b += (f'<path fill="{SHADE}" d="M{x0},90 C{256+s*80},78 {256+s*170},86 {256+s*240},112 '
              f'L{256+s*240},214 C{256+s*160},256 {256+s*70},252 {x0},238 Z"/>')
        b += (f'<path fill="none" stroke="{LINE}" stroke-width="6" stroke-linecap="round" '
              f'd="M{256+s*240},212 C{256+s*160},254 {256+s*70},250 {x0},236"/>')
        # obliques sweep in from under the jacket
        b += (f'<path fill="none" stroke="{LINE}" stroke-width="6" stroke-linecap="round" '
              f'd="M{256+s*170},250 C{256+s*120},310 {256+s*96},400 {256+s*88},520"/>')
    for i, y in enumerate((276, 340, 404)):
        w = 66 - i*6
        for s in (-1, 1):
            x = 256 + 7 if s > 0 else 256 - 7 - w
            b += f'<rect x="{x}" y="{y}" width="{w}" height="56" rx="20" fill="{SHADE}"/>'
    b += f'<path stroke="{LINE}" stroke-width="4" stroke-linecap="round" d="M256,262 V520"/>'
    return b

def jacket():
    j = f'<path fill="{D}" fill-rule="evenodd" d="M-20,-20H532V532H-20Z M{4*K},-1 L256,{TIP} L{96*K},-1Z"/>'
    j += f'<path fill="{LAP}" d="M{-6*K},-1H{4*K}L256,{TIP}H{44*K}L{-6*K},{28*K}Z"/>'
    j += f'<path fill="{LAP}" d="M{106*K},-1H{96*K}L256,{TIP}H{56*K}L{106*K},{28*K}Z"/>'
    return j

def bowtie(scale, cy=30):
    kk, ox, oy = scale, 256 - 50*scale, cy - 29*scale
    P = lambda x, y: f"{ox+x*kk:.1f},{oy+y*kk:.1f}"
    o = f' stroke="{BLUE}" stroke-width="{1.6*kk:.1f}" stroke-linejoin="round"'
    return (f'<path fill="{D}"{o} d="M{P(46.5,29)} L{P(31,18)} Q{P(27,16)} {P(27,20)} V{oy+38*kk:.1f} Q{P(27,42)} {P(31,40)}Z"/>'
            f'<path fill="{D}"{o} d="M{P(53.5,29)} L{P(69,18)} Q{P(73,16)} {P(73,20)} V{oy+38*kk:.1f} Q{P(73,42)} {P(69,40)}Z"/>'
            f'<rect x="{ox+43.5*kk:.1f}" y="{oy+21.5*kk:.1f}" width="{13*kk:.1f}" height="{15*kk:.1f}" rx="{3.5*kk:.1f}" fill="{D}" stroke="{BLUE}" stroke-width="{2*kk:.1f}"/>')

def ribbon(kind, end_y, k=1.0):
    if kind == "wide":
        r = ""
        for s in (-1, 1):
            r += f'<path fill="{D}" d="M{256+s*72-s*32*k},0 H{256+s*72+s*32*k} L{256+s*36*k},{end_y} H{256+s*2}Z"/>'
            r += f'<path fill="{STRIPE}" d="M{256+s*72-s*6*k},0 H{256+s*72+s*6*k} L{256+s*(18*k+3)},{end_y} H{256+s*(18*k-3)}Z"/>'
        return r
    if kind == "cord":
        return "".join(f'<path fill="none" stroke="{D}" stroke-width="9" stroke-linecap="round" d="M{256+s*70},-5 L{256+s*8},{end_y}"/>' for s in (-1, 1))
    return "".join(f'<path fill="{D}" d="M{256+s*71-s*13*k},0 H{256+s*71+s*13*k} L{256+s*(2+18*k)},{end_y} H{256+s*2}Z"/>' for s in (-1, 1))

def medal(rings, cy=222, r=56):
    m = f'<circle cx="256" cy="{cy}" r="{r}" fill="{PALE}" stroke="{D}" stroke-width="6"/>'
    if rings == 2:
        m += f'<circle cx="256" cy="{cy}" r="{r-16}" fill="none" stroke="{D}" stroke-width="6"/>' + dumbbell(256, cy, 25, D)
    else:
        m += dumbbell(256, cy, 31, D)
    return m

def make(name, band="normal", pendant="medal2", bow=2.0, rk=1.0):
    b = body()
    if pendant == "charm":
        b += ribbon("cord", 206)
        b += f'<circle cx="256" cy="212" r="12" fill="none" stroke="{D}" stroke-width="7"/>'
        b += f'<path stroke="{D}" stroke-width="7" stroke-linecap="round" d="M256,224 V240"/>'
        b += dumbbell(256, 274, 66, PALE, stroke=D, sw=5)
    else:
        b += ribbon(band, 182 if band == "wide" else 196, rk)
        b += medal(2 if pendant == "medal2" else 1)
    b += jacket() + bowtie(bow)
    open(os.path.join(OUT, name + ".svg"), "w").write(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">{b}</svg>')

make("training-M1-clean")                                            # same design, muscles under the tux
make("training-M2-charm", pendant="charm")                           # dumbbell as the necklace charm
make("training-M3-wide-band", band="wide")                           # wider striped ribbon
make("training-M4-single-ring", pendant="medal1")                    # no inner circle, bigger dumbbell
make("training-M5-big-bow", bow=2.6, rk=1.9)                                 # larger bowtie
make("training-M6-combo", band="wide", pendant="medal1", bow=2.6, rk=1.3)    # wide band + single ring + big bow
print(sorted(os.listdir(OUT)))

# M7: no tux — bare muscles, a wide black medal ribbon makes the V
b = body()
L = "M6,-2 L140,-2 L290,288 L218,288Z"
R = "M506,-2 L372,-2 L222,288 L294,288Z"
b += f'<path fill="{D}" d="{L}"/>'
b += f'<path fill="{LAP}" d="M64,-2 L82,-2 L258,288 L246,288Z"/>'
b += f'<path fill="#000" opacity="0.3" d="{R}" transform="translate(-8 0)"/>'
b += f'<path fill="{D}" d="{R}"/>'
b += f'<path fill="{LAP}" d="M448,-2 L430,-2 L254,288 L266,288Z"/>'
b += f'<rect x="200" y="268" width="112" height="32" rx="9" fill="{D}" stroke="{PALE}" stroke-width="5"/>'
b += f'<circle cx="256" cy="350" r="76" fill="{PALE}" stroke="{D}" stroke-width="7"/>'
b += dumbbell(256, 350, 44, D)
open(os.path.join(OUT, "training-M7-ribbon-only.svg"), "w").write(
    f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">{b}</svg>')
