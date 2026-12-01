import math, os, random
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

OUT = os.path.join(os.path.dirname(__file__), "svg")
os.makedirs(OUT, exist_ok=True)

ANTON = TTFont("/usr/share/fonts/truetype/google-fonts/ofl/anton/Anton-Regular.ttf")
GS = ANTON.getGlyphSet()
CMAP = ANTON.getBestCmap()
UPM = ANTON["head"].unitsPerEm


def text(s, x, y, size, fill, anchor="middle", track=0):
    """Anton text converted to a path (no font dependency). y = baseline."""
    sc = size / UPM
    widths = [GS[CMAP[ord(c)]].width * sc for c in s]
    total = sum(widths) + track * (len(s) - 1)
    cx = x - total / 2 if anchor == "middle" else (x - total if anchor == "end" else x)
    pen = SVGPathPen(GS)
    for c, w in zip(s, widths):
        GS[CMAP[ord(c)]].draw(TransformPen(pen, (sc, 0, 0, -sc, cx, y)))
        cx += w + track
    return f'<path fill="{fill}" d="{pen.getCommands()}"/>'


def bez(p0, p1, p2, p3=None, n=60):
    pts = []
    for i in range(n + 1):
        t = i / n
        if p3 is None:
            x = (1-t)**2*p0[0] + 2*(1-t)*t*p1[0] + t*t*p2[0]
            y = (1-t)**2*p0[1] + 2*(1-t)*t*p1[1] + t*t*p2[1]
        else:
            x = (1-t)**3*p0[0] + 3*(1-t)**2*t*p1[0] + 3*(1-t)*t*t*p2[0] + t**3*p3[0]
            y = (1-t)**3*p0[1] + 3*(1-t)**2*t*p1[1] + 3*(1-t)*t*t*p2[1] + t**3*p3[1]
        pts.append((x, y))
    return pts


def brush(pts, w, fill="#141414", skew=0.35, blunt=0.0):
    """Tapered calligraphic stroke along pts (Readwing gull style)."""
    n = len(pts) - 1
    L, R = [], []
    for i, (x, y) in enumerate(pts):
        a = pts[max(i-1, 0)]; b = pts[min(i+1, n)]
        dx, dy = b[0]-a[0], b[1]-a[1]; d = math.hypot(dx, dy) or 1
        nx, ny = -dy/d, dx/d
        t = i / n
        # peak shifted along stroke -> one fat end, one hairline end
        tt = t ** (1 + skew) if skew >= 0 else 1 - (1 - t) ** (1 - skew)
        ww = w * max(math.sin(math.pi * tt), blunt * (1 - t)) ** 0.75 / 2
        L.append((x + nx*ww, y + ny*ww)); R.append((x - nx*ww, y - ny*ww))
    poly = L + R[::-1]
    return f'<path fill="{fill}" d="M' + " L".join(f"{x:.1f},{y:.1f}" for x, y in poly) + 'Z"/>'


def svg(name, body, defs=""):
    s = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">'
         f'{"<defs>"+defs+"</defs>" if defs else ""}{body}</svg>')
    with open(os.path.join(OUT, name + ".svg"), "w") as f:
        f.write(s)


BG = '<rect width="512" height="512" fill="{}"/>'

# ---------------------------------------------------------------- Sir Knote family
SK_DARK, SK_GREY, SK_MINT = "#101713", "#2C3831", "#90EFAC"
def sk_lapels(tip_y=491.5, inset=0):
    k = 5.12
    return (f'<path fill="{SK_GREY}" d="M{-6*k},0H{4*k+inset}L{256},{tip_y}H{44*k}L{-6*k},{28*k}Z"/>'
            f'<path fill="{SK_GREY}" d="M{106*k},0H{96*k-inset}L{256},{tip_y}H{56*k}L{106*k},{28*k}Z"/>')

def dumbbell(cx, cy, s, fill):
    # s = half bar length
    return (f'<rect x="{cx-s}" y="{cy-s*0.11}" width="{2*s}" height="{s*0.22}" rx="{s*0.08}" fill="{fill}"/>'
            f'<rect x="{cx-s*0.86}" y="{cy-s*0.52}" width="{s*0.30}" height="{s*1.04}" rx="{s*0.1}" fill="{fill}"/>'
            f'<rect x="{cx+s*0.56}" y="{cy-s*0.52}" width="{s*0.30}" height="{s*1.04}" rx="{s*0.1}" fill="{fill}"/>'
            f'<rect x="{cx-s*1.08}" y="{cy-s*0.32}" width="{s*0.2}" height="{s*0.64}" rx="{s*0.07}" fill="{fill}"/>'
            f'<rect x="{cx+s*0.88}" y="{cy-s*0.32}" width="{s*0.2}" height="{s*0.64}" rx="{s*0.07}" fill="{fill}"/>')

# T1: medal ribbon = the tux V, medal where the buttons were
tip = 262
body = BG.format(SK_DARK)
body += sk_lapels(tip_y=tip + 30)
body += f'<path fill="{SK_MINT}" d="M{4*5.12},0H{96*5.12}L256,{tip}Z"/>'
# ribbon folds converging to the tip (dark stripes)
for off in (-62, 62):
    body += f'<path fill="{SK_DARK}" d="M{256+off-7},0H{256+off+7}L{256+off*0.06+2.5},{tip-30}H{256+off*0.06-2.5}Z"/>'
body += f'<circle cx="256" cy="338" r="92" fill="{SK_MINT}"/>'
body += f'<circle cx="256" cy="338" r="71" fill="none" stroke="{SK_DARK}" stroke-width="9"/>'
body += dumbbell(256, 338, 44, SK_DARK)
body += f'<rect x="206" y="232" width="100" height="30" rx="8" fill="{SK_DARK}" stroke="{SK_MINT}" stroke-width="7"/>'
svg("training-A-sirknote-medal", body)

# C1: tux calendar — bowtie as the hanger, button-dots as the days
body = BG.format(SK_DARK) + sk_lapels()
body += f'<rect x="120" y="138" width="272" height="276" rx="30" fill="{SK_MINT}"/>'
# bowtie (Sir Knote geometry x2.7) straddling the card top
k, ox, oy = 2.9, 256 - 50*2.9, 204 - 29*2.9
def P(x, y): return f"{ox+x*k:.1f},{oy+y*k:.1f}"
bt = (f'<path fill="{SK_DARK}" d="M{P(46.5,29)} L{P(31,18)} Q{P(27,16)} {P(27,20)} V{oy+38*k:.1f} Q{P(27,42)} {P(31,40)}Z"/>'
      f'<path fill="{SK_DARK}" d="M{P(53.5,29)} L{P(69,18)} Q{P(73,16)} {P(73,20)} V{oy+38*k:.1f} Q{P(73,42)} {P(69,40)}Z"/>'
      f'<rect x="{ox+43.5*k:.1f}" y="{oy+21.5*k:.1f}" width="{13*k:.1f}" height="{15*k:.1f}" rx="{3.5*k:.1f}" fill="{SK_DARK}" stroke="{SK_MINT}" stroke-width="5"/>')
body += bt
for r, y in enumerate((282, 328, 374)):
    for c, x in enumerate((172, 228, 284, 340)):
        if (r, c) == (1, 2):
            body += f'<circle cx="{x}" cy="{y}" r="21" fill="none" stroke="{SK_DARK}" stroke-width="8"/>'
        else:
            body += f'<circle cx="{x}" cy="{y}" r="11" fill="{SK_DARK}"/>'
svg("calendar-A-sirknote-tux", body)

# ---------------------------------------------------------------- Readwing (brush on cream)
RW_BG, INK = "#F2EEE6", "#141414"

# T2: a barbell flexing under load, drawn like the gulls
body = BG.format(RW_BG)
bar = bez((70, 312), (256, 196), (442, 296))
body += brush(bar, 22, INK, skew=0.05, blunt=0.35)
def plate(t, h, w, pts=bar, lean=0):
    i = int(t * (len(pts)-1)); x, y = pts[i]
    a, b = pts[max(i-1, 0)], pts[min(i+1, len(pts)-1)]
    ang = math.atan2(b[1]-a[1], b[0]-a[0]) + lean
    nx, ny = -math.sin(ang), math.cos(ang)
    p0 = (x - nx*h*0.55, y - ny*h*0.55); p2 = (x + nx*h*0.45, y + ny*h*0.45)
    p1 = (x + math.cos(ang)*w*0.12, y + math.sin(ang)*w*0.12)
    return brush(bez(p0, p1, p2, n=30), w, INK, skew=0.1, blunt=0.85)
body += plate(0.14, 150, 34) + plate(0.22, 104, 26) + plate(0.86, 150, 34) + plate(0.78, 104, 26)
svg("training-B-readwing-barbell", body)

# C2: brush-dash days, one circled by a loose loop
random.seed(7)
body = BG.format(RW_BG)
body += brush(bez((118, 150), (260, 132), (398, 146)), 15, INK, skew=0.4)  # header stroke
for r, y in enumerate((222, 290, 358)):
    for c, x in enumerate((128, 192, 256, 320, 384)):
        if r == 2 and c > 2:
            continue
        a = random.uniform(-0.14, 0.04); L = random.uniform(15, 19)
        p0 = (x - L*math.cos(a), y - L*math.sin(a)); p2 = (x + L*math.cos(a), y + L*math.sin(a))
        body += brush(bez(p0, ((p0[0]+p2[0])/2, (p0[1]+p2[1])/2 - 5), p2, n=20), 18, INK, skew=0.15, blunt=0.55)
# loop around (320,290)
loop = []
for i in range(81):
    t = i / 80; th = -2.6 + t * (2*math.pi + 0.7)
    rx, ry = 50 + 8*t, 38 + 6*t
    loop.append((318 + rx*math.cos(th), 292 + ry*math.sin(th) - 6*t))
body += brush(loop, 12, INK, skew=-0.2, blunt=0.3)
svg("calendar-B-readwing-circled", body)

# ---------------------------------------------------------------- Ace Card (scorecard close-up)
AC_INK, AC_PAPER = "#141713", "#F6F4EF"
AC_BLUE, AC_CREAM, AC_PINK = "#DCE7EF", "#F1E6D3", "#F1DEDA"
AC_Y, AC_O = "#F9B80F", "#E8890C"

def card(rows, cols, rot, cells, extra=""):
    g = f'<g transform="rotate({rot} 256 256)">'
    g += f'<rect x="-160" y="-160" width="832" height="832" fill="{AC_PAPER}"/>'
    y0 = -160
    for (y1, color) in rows:
        g += f'<rect x="-160" y="{y0}" width="832" height="{y1-y0}" fill="{color}"/>'; y0 = y1
    lines = "".join(f"M-160,{y}H672" for y, _ in rows[:-1]) + "".join(f"M{x},{rows[0][0]}V700" for x in cols)
    g += f'<path stroke="{AC_INK}" stroke-width="5" fill="none" d="{lines}"/>'
    g += f'<path stroke="{AC_PAPER}" stroke-opacity="0.3" stroke-width="4" fill="none" d="' + "".join(f"M{x},-160V{rows[0][0]}" for x in cols) + '"/>'
    g += cells + extra + "</g>"
    return g

# T3: training log close-up — bar + yellow plate sliding in like the disc
cols = (150, 322)
cells = (text("KG", 62, 92, 64, AC_PAPER) + text("REPS", 236, 92, 64, AC_PAPER) + text("SET", 418, 92, 64, AC_PAPER)
         + text("80", 66, 222, 96, AC_INK) + text("5", 236, 222, 96, AC_INK)
         + text("85", 66, 372, 96, AC_INK) + text("5", 236, 372, 96, AC_INK)
         + f'<circle cx="418" cy="332" r="58" fill="none" stroke="{AC_INK}" stroke-width="8"/>'
         + f'<circle cx="418" cy="332" r="44" fill="none" stroke="{AC_INK}" stroke-width="6"/>'
         + f'<path d="M396,334 L412,350 L442,316" fill="none" stroke="{AC_INK}" stroke-width="12" stroke-linecap="round" stroke-linejoin="round"/>')
extra = (f'<path fill="{AC_INK}" d="M-160,232 L-160,262 L396,212 L396,202Z"/>'
         f'<ellipse cx="422" cy="196" rx="32" ry="92" fill="{AC_O}" transform="rotate(8 422 196)"/>'
         f'<ellipse cx="415" cy="194" rx="28" ry="90" fill="{AC_Y}" transform="rotate(8 415 194)"/>'
         f'<ellipse cx="415" cy="194" rx="6" ry="18" fill="{AC_O}" opacity="0.6" transform="rotate(8 415 194)"/>')
svg("training-C-acecard-log", card([(122, AC_INK), (268, AC_BLUE), (414, AC_CREAM), (700, AC_PINK)], cols, 3, cells, extra))

# C3: month close-up — ISO week column, today double-ringed, multi-day event pill
cols = (96, 252, 408)
cells = (text("MO", 174, 92, 62, AC_PAPER) + text("TU", 330, 92, 62, AC_PAPER) + text("WE", 470, 92, 62, AC_PAPER)
         + text("48", 48, 176, 40, "#8A938C") + text("49", 48, 326, 40, "#8A938C")
         + text("23", 174, 230, 100, AC_INK) + text("25", 470, 230, 100, AC_INK)
         + f'<circle cx="330" cy="192" r="62" fill="none" stroke="{AC_INK}" stroke-width="8"/>'
         + f'<circle cx="330" cy="192" r="48" fill="none" stroke="{AC_INK}" stroke-width="6"/>'
         + text("24", 330, 222, 80, AC_INK)
         + text("30", 174, 360, 84, AC_INK) + text("1", 330, 360, 84, AC_INK) + text("2", 470, 360, 84, AC_INK))
extra = (f'<rect x="132" y="380" width="560" height="34" rx="17" fill="{AC_O}"/>'
         f'<rect x="132" y="374" width="560" height="32" rx="16" fill="{AC_Y}"/>')
svg("calendar-C-acecard-month", card([(122, AC_INK), (270, AC_BLUE), (432, AC_CREAM), (700, AC_PINK)], cols, -3, cells, extra))

# ---------------------------------------------------------------- Blund (cream monoline on deep gradient)
CREAM = "#F1E4C8"
def grad(id_, a, b):
    return f'<linearGradient id="{id_}" x1="0" y1="0" x2="0" y2="1"><stop stop-color="{a}"/><stop offset="1" stop-color="{b}"/></linearGradient>'
LN = f'fill="none" stroke="{CREAM}" stroke-linecap="round" stroke-linejoin="round"'

# T4: kettlebell + three effort ticks (the lashes, flipped up)
body = '<rect width="512" height="512" fill="url(#g)"/>'
body += f'<path {LN} stroke-width="16" d="M194,250 C170,150 342,150 318,250"/>'
body += f'<path {LN} stroke-width="16" d="M194,250 A92,92 0 0,0 211,398 H301 A92,92 0 0,0 318,250 A92,92 0 0,0 194,250 Z"/>'
body += f'<path {LN} stroke-width="11" d="M256,140 V114 M194,152 L180,130 M318,152 L332,130"/>'
svg("training-D-blund-kettlebell", body, grad("g", "#2E1A1C", "#170C0E"))

# C4: rising sun arc over a week of ticks (today longest)
body = '<rect width="512" height="512" fill="url(#g)"/>'
body += f'<path {LN} stroke-width="16" d="M174,262 A82,82 0 0,1 338,262"/>'
body += f'<path {LN} stroke-width="16" d="M132,262 H380"/>'
for i, x in enumerate(range(166, 347, 30)):
    h = 44 if i == 3 else 26
    body += f'<path {LN} stroke-width="11" d="M{x},300 V{300+h}"/>'
svg("calendar-D-blund-sunrise", body, grad("g", "#16304A", "#0A1626"))

# ---------------------------------------------------------------- 1Breath (flat illustration)
SKY, G1, G2, G3, G4, SEED = "#A9DBF2", "#3FAE5A", "#2E8E47", "#5CC56E", "#216633", "#B07A4E"
def blade(x0, x1, tipx, tipy, color, bend=0.5):
    cx = x0 + (tipx - x0) * bend
    return (f'<path fill="{color}" d="M{x0},530 Q{cx},{(530+tipy)/2} {tipx},{tipy} '
            f'Q{x1 + (tipx-x1)*bend*0.6},{(530+tipy)/2+20} {x1},530Z"/>')
def grass():
    return (blade(10, 70, 40, 360, G2, 0.2) + blade(60, 120, 30, 300, G1, 0.6) + blade(120, 200, 250, 330, G3, 0.4)
            + blade(240, 300, 200, 380, G2) + blade(300, 380, 470, 300, G1, 0.3) + blade(380, 440, 520, 380, G3)
            + blade(430, 500, 420, 340, G2, 0.5))

# T5: morning track sweeping through the grass
body = BG.format(SKY)
body += '<circle cx="372" cy="196" r="58" fill="#FFF3C4"/>'
body += f'<path fill="{G3}" d="M-10,300 Q256,262 522,300 V520 H-10Z"/>'
body += '<path fill="#D9674A" d="M110,520 C150,420 300,350 330,296 L372,298 C352,370 270,440 300,520Z"/>'
body += '<path fill="none" stroke="#FFFFFF" stroke-width="5" d="M168,520 C200,430 318,360 344,297 M236,520 C252,440 330,370 358,297"/>'
body += blade(0, 70, 30, 360, G2, 0.2) + blade(50, 110, 20, 300, G1, 0.6) + blade(400, 470, 520, 340, G1, 0.3) + blade(450, 520, 430, 380, G2, 0.5)
svg("training-E-onebreath-track", body)

# C5: tear-off pad in the grass, pages drifting off like seeds
def page(x, y, w, h, rot, op=1, num=None):
    s = f'<g transform="rotate({rot} {x+w/2} {y+h/2})" opacity="{op}">'
    s += f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{w*0.08}" fill="#FFFFFF"/>'
    s += f'<path fill="{G1}" d="M{x},{y+h*0.26} V{y+w*0.08} Q{x},{y} {x+w*0.08},{y} H{x+w-w*0.08} Q{x+w},{y} {x+w},{y+w*0.08} V{y+h*0.26}Z"/>'
    if num:
        s += text(num, x + w/2, y + h*0.86, h*0.5, G4)
    return s + "</g>"
body = BG.format(SKY)
body += page(108, 168, 196, 214, -4, num="29")
body += f'<rect x="150" y="150" width="14" height="38" rx="7" fill="{SEED}" transform="rotate(-4 207 275)"/>'
body += f'<rect x="246" y="150" width="14" height="38" rx="7" fill="{SEED}" transform="rotate(-4 207 275)"/>'
body += page(316, 118, 82, 90, 24, 1) + page(392, 72, 56, 62, 38, 0.85) + page(438, 166, 40, 44, 52, 0.7)
body += grass()
svg("calendar-E-onebreath-pages", body)

# ---------------------------------------------------------------- Disc golf exploration style (pastel + bold black glyph + dotted line)
K = "#141713"
def dots(pts, r=6.5, every=1):
    return "".join(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{r}" fill="{K}"/>' for x, y in pts[::every])

# T6: kettlebell with a dotted swing arc (flightline)
body = BG.format("#C6EBC0")
body += f'<rect x="70" y="402" width="70" height="16" rx="8" fill="{K}"/>'
arc = bez((112, 384), (120, 220), (232, 196), n=9)
body += dots(arc[:-1])
body += f'<path fill="{K}" fill-rule="evenodd" d="M226,232 C206,150 362,150 342,232 Z M250,220 C244,180 324,180 318,220 Z"/>'
body += f'<path fill="{K}" d="M222,226 H346 A88,88 0 1,1 222,226 Z"/>'
body += f'<ellipse cx="284" cy="268" rx="40" ry="9" fill="#FFFFFF" transform="rotate(-6 284 268)"/>'
svg("training-F-glyph-swing", body)

# C6: bold calendar glyph, dotted path hopping days into a ringed target
body = BG.format("#F7E39A")
body += f'<rect x="112" y="130" width="288" height="270" rx="34" fill="#FFFFFF" stroke="{K}" stroke-width="20"/>'
body += f'<path fill="{K}" d="M112,164 Q112,130 146,130 H366 Q400,130 400,164 V196 H112Z"/>'
body += f'<rect x="168" y="100" width="22" height="56" rx="11" fill="{K}"/><rect x="322" y="100" width="22" height="56" rx="11" fill="{K}"/>'
pos = {(r, c): (172 + c*56, 244 + r*50) for r in range(3) for c in range(4)}
for (r, c), (x, y) in pos.items():
    if (r, c) in ((0, 0), (2, 3)):
        continue
    body += f'<rect x="{x-14}" y="{y-12}" width="28" height="24" rx="6" fill="{K}" opacity="0.18"/>'
body += f'<rect x="{pos[(0,0)][0]-16}" y="{pos[(0,0)][1]-14}" width="32" height="28" rx="7" fill="{K}"/>'
path = bez(pos[(0, 0)], (300, 176), pos[(2, 3)], n=9)
body += dots(path[1:-1], 6)
x, y = pos[(2, 3)]
body += f'<circle cx="{x}" cy="{y}" r="24" fill="none" stroke="{K}" stroke-width="9"/><circle cx="{x}" cy="{y}" r="8" fill="{K}"/>'
svg("calendar-F-glyph-hop", body)
print("ok", sorted(os.listdir(OUT)))
