import math, os
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

OUT = os.path.join(os.path.dirname(__file__), "svg2")
os.makedirs(OUT, exist_ok=True)
F = TTFont("/usr/share/fonts/truetype/google-fonts/ofl/anton/Anton-Regular.ttf")
GS, CM, UPM = F.getGlyphSet(), F.getBestCmap(), F["head"].unitsPerEm

def text(s, x, y, size, fill):
    sc = size / UPM
    ws = [GS[CM[ord(c)]].width * sc for c in s]
    cx = x - sum(ws) / 2
    pen = SVGPathPen(GS)
    for c, w in zip(s, ws):
        GS[CM[ord(c)]].draw(TransformPen(pen, (sc, 0, 0, -sc, cx, y))); cx += w
    return f'<path fill="{fill}" d="{pen.getCommands()}"/>'

def svg(name, body, defs=""):
    open(os.path.join(OUT, name + ".svg"), "w").write(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">'
        f'{"<defs>"+defs+"</defs>" if defs else ""}{body}</svg>')

def lin(id_, a, b, x2=0, y2=1):
    return f'<linearGradient id="{id_}" x1="0" y1="0" x2="{x2}" y2="{y2}"><stop stop-color="{a}"/><stop offset="1" stop-color="{b}"/></linearGradient>'

def dumbbell(cx, cy, s, fill):
    return (f'<rect x="{cx-s}" y="{cy-s*0.11}" width="{2*s}" height="{s*0.22}" rx="{s*0.08}" fill="{fill}"/>'
            f'<rect x="{cx-s*0.86}" y="{cy-s*0.52}" width="{s*0.30}" height="{s*1.04}" rx="{s*0.1}" fill="{fill}"/>'
            f'<rect x="{cx+s*0.56}" y="{cy-s*0.52}" width="{s*0.30}" height="{s*1.04}" rx="{s*0.1}" fill="{fill}"/>'
            f'<rect x="{cx-s*1.08}" y="{cy-s*0.32}" width="{s*0.2}" height="{s*0.64}" rx="{s*0.07}" fill="{fill}"/>'
            f'<rect x="{cx+s*0.88}" y="{cy-s*0.32}" width="{s*0.2}" height="{s*0.64}" rx="{s*0.07}" fill="{fill}"/>')

# ======================================================= Sir Knote family, blue, muscles + medal
D, LAP, BLUE, SHADE, LINE, PALE = "#0E131B", "#26303F", "#8CC4FF", "#6CA8F0", "#3D6FB8", "#EAF3FF"
tip = 640
hw = lambda y: 236 * (1 - y / tip)          # half-width of the shirt V at height y
b = f'<rect width="512" height="512" fill="{D}"/>'
k = 5.12
b += f'<path fill="{LAP}" d="M{-6*k},0H{4*k}L256,{tip}H{44*k}L{-6*k},{28*k}Z"/>'
b += f'<path fill="{LAP}" d="M{106*k},0H{96*k}L256,{tip}H{56*k}L{106*k},{28*k}Z"/>'
b += f'<path fill="{BLUE}" d="M{4*k},0H{96*k}L256,{tip}Z"/>'
# pecs
for sgn in (-1, 1):
    x0 = 256 + sgn * 6
    xe = 256 + sgn * (hw(150) - 6)
    b += (f'<path fill="{SHADE}" d="M{x0},96 C{256+sgn*70},84 {256+sgn*140},92 {xe},128 '
          f'C{256+sgn*150},212 {256+sgn*92},244 {x0},232 Z"/>')
    b += (f'<path fill="none" stroke="{LINE}" stroke-width="7" stroke-linecap="round" '
          f'd="M{256+sgn*150},200 C{256+sgn*120},238 {256+sgn*60},244 {256+sgn*8},234"/>')
# abs: 3 rows x 2
for i, y in enumerate((276, 340, 404)):
    w = 66 - i * 6
    for sgn in (-1, 1):
        x = 256 + sgn * 8 if sgn > 0 else 256 - 8 - w
        b += f'<rect x="{x}" y="{y}" width="{w}" height="56" rx="20" fill="{SHADE}"/>'
b += f'<path stroke="{LINE}" stroke-width="5" stroke-linecap="round" d="M256,268 V470"/>'
# obliques
for sgn in (-1, 1):
    b += (f'<path fill="none" stroke="{LINE}" stroke-width="6" stroke-linecap="round" '
          f'd="M{256+sgn*104},270 C{256+sgn*94},340 {256+sgn*88},400 {256+sgn*84},460"/>')
# medal ribbon (two straps from the collar) + medal on the sternum
for sgn in (-1, 1):
    b += f'<path fill="{D}" d="M{256+sgn*58},0 H{256+sgn*84} L{256+sgn*20},196 H{256+sgn*2}Z"/>'
b += f'<circle cx="256" cy="222" r="56" fill="{PALE}" stroke="{D}" stroke-width="6"/>'
b += f'<circle cx="256" cy="222" r="40" fill="none" stroke="{D}" stroke-width="6"/>'
b += dumbbell(256, 222, 25, D)
# bowtie (Sir Knote geometry) at the collar
kk, ox, oy = 2.0, 256 - 50*2.0, 30 - 29*2.0
P = lambda x, y: f"{ox+x*kk:.1f},{oy+y*kk:.1f}"
b += (f'<path fill="{D}" d="M{P(46.5,29)} L{P(31,18)} Q{P(27,16)} {P(27,20)} V{oy+38*kk:.1f} Q{P(27,42)} {P(31,40)}Z"/>'
      f'<path fill="{D}" d="M{P(53.5,29)} L{P(69,18)} Q{P(73,16)} {P(73,20)} V{oy+38*kk:.1f} Q{P(73,42)} {P(69,40)}Z"/>'
      f'<rect x="{ox+43.5*kk:.1f}" y="{oy+21.5*kk:.1f}" width="{13*kk:.1f}" height="{15*kk:.1f}" rx="7" fill="{D}" stroke="{BLUE}" stroke-width="4"/>')
svg("training-A2-sirknote-blue-muscle", b)

# ======================================================= TRAINING, new
# T1 bumper plate
b = '<rect width="512" height="512" fill="#EEF1F6"/>'
b += '<circle cx="256" cy="268" r="206" fill="#C7CFDB"/>'
b += '<circle cx="256" cy="256" r="206" fill="#2457D6"/>'
b += '<circle cx="256" cy="256" r="150" fill="#1C46B0"/>'
b += '<circle cx="256" cy="256" r="138" fill="#2457D6"/>'
b += '<circle cx="256" cy="256" r="64" fill="url(#hub)"/>'
b += '<circle cx="256" cy="256" r="26" fill="#1A1F29"/>'
b += text("20", 256, 106, 50, "#FFFFFF") + text("KG", 256, 452, 50, "#FFFFFF")
svg("training-N1-bumper-plate", b, lin("hub", "#EEF1F5", "#9AA3B0", 1, 1))

# T2 loaded barbell, colour-coded plates
b = '<rect width="512" height="512" fill="#171A21"/>'
b += '<rect x="24" y="248" width="464" height="16" rx="8" fill="#B9C0CB"/>'
plates = [(34, 270, "#E5484D"), (30, 236, "#3E7BFA"), (26, 186, "#F5C542"), (22, 144, "#3DBE6E")]
for sgn in (-1, 1):
    edge = 256 + sgn * 92
    b += f'<rect x="{edge - 6 if sgn>0 else edge - 10}" y="230" width="16" height="52" rx="5" fill="#DCE1E8"/>'
    x = edge + sgn * 10
    for w, h, c in plates:
        rx = x if sgn > 0 else x - w
        b += f'<rect x="{rx}" y="{256-h/2}" width="{w}" height="{h}" rx="9" fill="{c}"/>'
        b += f'<rect x="{rx+w*0.25}" y="{256-h/2+10}" width="{w*0.18}" height="{h-20}" rx="3" fill="#FFFFFF" opacity="0.22"/>'
        x += sgn * (w + 4)
svg("training-N2-loaded-barbell", b)

# T3 flexed arm
b = '<rect width="512" height="512" fill="url(#bg)"/>'
arm = "#FFF3E4"
b += (f'<path fill="{arm}" d="M-10,300 C70,236 150,186 226,214 C252,224 262,244 266,262 '
      f'L284,196 L372,196 L398,320 C410,378 370,414 316,414 L-10,414 Z"/>')
b += f'<rect x="262" y="106" width="130" height="112" rx="46" fill="{arm}"/>'
b += '<path fill="none" stroke="#F06A2A" stroke-width="9" stroke-linecap="round" d="M300,138 V176 M338,138 V176"/>'
b += '<path fill="none" stroke="#F06A2A" stroke-width="9" stroke-linecap="round" d="M150,232 C180,226 206,236 220,254"/>'
b += '<path fill="#FFFFFF" opacity="0.5" d="M120,236 C150,214 186,206 212,214 C184,214 154,224 130,244Z"/>'
svg("training-N3-flexed-arm", b, lin("bg", "#FF9A45", "#FF6A2B", 1, 1))

# T4 sets checklist
LIME = "#C6F432"
b = '<rect width="512" height="512" fill="#17171C"/>'
for i, y in enumerate((150, 256, 362)):
    done = i < 2
    if done:
        b += f'<rect x="96" y="{y-36}" width="72" height="72" rx="20" fill="{LIME}"/>'
        b += f'<path d="M114,{y} L128,{y+15} L152,{y-14}" fill="none" stroke="#17171C" stroke-width="11" stroke-linecap="round" stroke-linejoin="round"/>'
    else:
        b += f'<rect x="100" y="{y-32}" width="64" height="64" rx="17" fill="none" stroke="{LIME}" stroke-width="8"/>'
    w = (210, 170, 190)[i]
    b += f'<rect x="200" y="{y-20}" width="{w}" height="18" rx="9" fill="#FFFFFF" opacity="{0.9 if done else 0.45}"/>'
    b += f'<rect x="200" y="{y+10}" width="{w*0.5:.0f}" height="12" rx="6" fill="#FFFFFF" opacity="{0.35 if done else 0.2}"/>'
svg("training-N4-sets-checklist", b)

# T5 chunky dumbbell on a vivid gradient
b = '<rect width="512" height="512" fill="url(#bg)"/>'
g = '<g transform="rotate(-32 256 256)">'
g += '<rect x="166" y="236" width="180" height="40" rx="12" fill="url(#bar)"/>'
for x in range(190, 330, 16):
    g += f'<rect x="{x}" y="240" width="5" height="32" rx="2" fill="#5B5F6B" opacity="0.35"/>'
for x0 in (86, 346):
    g += f'<rect x="{x0}" y="160" width="80" height="192" rx="30" fill="url(#head)"/>'
    g += f'<rect x="{x0+14}" y="176" width="14" height="160" rx="7" fill="#FFFFFF" opacity="0.55"/>'
g += '</g>'
b += f'<g transform="translate(0 14)" opacity="0.25">{g.replace("url(#head)", "#1B0F3A").replace("url(#bar)", "#1B0F3A")}</g>' + g
svg("training-N5-gradient-dumbbell", b,
    lin("bg", "#8B5CF6", "#22C1C3", 1, 1) + lin("head", "#FFFFFF", "#C9CFE0") + lin("bar", "#E9ECF2", "#9EA5B4"))

# T6 rest-timer stopwatch
b = '<rect width="512" height="512" fill="#FFD43B"/>'
b += '<rect x="228" y="70" width="56" height="44" rx="12" fill="#1B1B1F"/>'
b += '<rect x="244" y="100" width="24" height="40" fill="#1B1B1F"/>'
b += '<rect x="356" y="128" width="40" height="30" rx="10" fill="#1B1B1F" transform="rotate(42 376 143)"/>'
b += '<circle cx="256" cy="290" r="160" fill="#1B1B1F"/>'
b += '<circle cx="256" cy="290" r="126" fill="#FFFFFF"/>'
a = math.radians(125)
ex, ey = 256 + 112 * math.sin(a), 290 - 112 * math.cos(a)
b += f'<path fill="#FF6B4A" d="M256,290 L256,178 A112,112 0 0,1 {ex:.1f},{ey:.1f} Z"/>'
for i in range(12):
    t = math.radians(i * 30); r0 = 104 if i % 3 else 96
    b += (f'<path stroke="#1B1B1F" stroke-width="{8 if i%3==0 else 5}" stroke-linecap="round" '
          f'd="M{256+r0*math.sin(t):.1f},{290-r0*math.cos(t):.1f} L{256+116*math.sin(t):.1f},{290-116*math.cos(t):.1f}"/>')
b += f'<path stroke="#1B1B1F" stroke-width="10" stroke-linecap="round" d="M256,290 L{256+92*math.sin(a):.1f},{290-92*math.cos(a):.1f}"/>'
b += '<circle cx="256" cy="290" r="14" fill="#1B1B1F"/>'
svg("training-N6-rest-stopwatch", b)

# ======================================================= CALENDAR, new
# C1 page curl
NAVY, CORAL = "#1F2A44", "#FF6B4A"
b = f'<rect width="512" height="512" fill="{CORAL}"/>'
b += '<path fill="#000" opacity="0.14" d="M142,112 H374 Q402,112 402,140 V332 L302,432 H142 Q114,432 114,404 V140 Q114,112 142,112Z"/>'
b += '<path fill="#FFFFFF" d="M140,96 H372 Q400,96 400,124 V316 L300,416 H140 Q112,416 112,388 V124 Q112,96 140,96Z"/>'
b += f'<path fill="{NAVY}" d="M112,176 V124 Q112,96 140,96 H372 Q400,96 400,124 V176Z"/>'
b += '<path fill="url(#fold)" d="M400,316 L300,416 Q306,340 318,328 Q330,318 400,316Z"/>'
for x in (176, 316):
    b += f'<rect x="{x}" y="66" width="20" height="64" rx="10" fill="{NAVY}" stroke="{CORAL}" stroke-width="6"/>'
for r in range(3):
    for c in range(4):
        x, y = 160 + c * 58, 226 + r * 54
        if r == 2 and c == 3:
            continue
        fill = CORAL if (r, c) == (1, 2) else "#E3E7EF"
        b += f'<rect x="{x-17}" y="{y-15}" width="34" height="30" rx="8" fill="{fill}"/>'
svg("calendar-N1-page-curl", b, lin("fold", "#FFFFFF", "#C9CFDB", 1, 1))

# C2 week bars
b = '<rect width="512" height="512" fill="#16181D"/>'
hs = [150, 196, 128, 250, 172, 112, 96]
cols = ["#5B8CFF", "#6F86F5", "#8A7FE8", "#FF7A59", "#C27BC5", "#D97A9E", "#E9797A"]
for i, (h, c) in enumerate(zip(hs, cols)):
    x = 108 + i * 46
    b += f'<rect x="{x}" y="{372-h}" width="32" height="{h}" rx="16" fill="{c}" opacity="{1 if i==3 else 0.5}"/>'
b += '<circle cx="262" cy="408" r="9" fill="#FF7A59"/>'
svg("calendar-N2-week-bars", b)

# C3 marker-circled day (new take on the circled day)
b = '<rect width="512" height="512" fill="#2F6BFF"/>'
b += '<rect x="96" y="104" width="320" height="304" rx="40" fill="#FFFFFF"/>'
b += '<path fill="#E9EFFE" d="M96,162 V144 Q96,104 136,104 H376 Q416,104 416,144 V162Z"/>'
for r in range(3):
    for c in range(4):
        x, y = 151 + c * 70, 210 + r * 66
        b += f'<rect x="{x-20}" y="{y-18}" width="40" height="36" rx="10" fill="{"#2F6BFF" if (r,c)==(1,2) else "#D7E1F7"}"/>'
pts = []
for i in range(90):
    t = i / 89; th = -2.3 + t * (2 * math.pi + 0.9)
    pts.append((291 + (48 + 10*t) * math.cos(th), 274 + (38 + 6*t) * math.sin(th) - 8*t))
b += '<path fill="none" stroke="#FFC93C" stroke-width="14" stroke-linecap="round" stroke-linejoin="round" d="M' + " L".join(f"{x:.1f},{y:.1f}" for x, y in pts) + '"/>'
svg("calendar-N3-marker-circle", b)

# C4 month ring
b = '<rect width="512" height="512" fill="url(#bg)"/>'
for i in range(30):
    t = math.radians(i * 12)
    x, y = 256 + 168 * math.sin(t), 256 - 168 * math.cos(t)
    if i == 28:
        b += f'<circle cx="{x:.1f}" cy="{y:.1f}" r="19" fill="#FF6B6B" stroke="#FFFFFF" stroke-width="5"/>'
    else:
        b += f'<circle cx="{x:.1f}" cy="{y:.1f}" r="9" fill="{"#FFB86B" if i < 28 else "#FFFFFF"}" opacity="{1 if i < 28 else 0.3}"/>'
b += text("29", 256, 322, 150, "#FFFFFF")
svg("calendar-N4-month-ring", b, lin("bg", "#4A3586", "#22163F"))

# C5 flip tile
b = '<rect width="512" height="512" fill="#F4B63E"/>'
b += '<rect x="132" y="128" width="248" height="290" rx="34" fill="#000" opacity="0.15"/>'
b += '<rect x="132" y="112" width="248" height="290" rx="34" fill="#1E1E24"/>'
b += '<path fill="#2B2B33" d="M132,257 V146 Q132,112 166,112 H346 Q380,112 380,146 V257Z"/>'
b += text("29", 256, 340, 196, "#FFFFFF")
b += '<rect x="120" y="253" width="272" height="8" fill="#F4B63E"/>'
b += '<rect x="120" y="243" width="22" height="28" rx="7" fill="#1E1E24"/><rect x="370" y="243" width="22" height="28" rx="7" fill="#1E1E24"/>'
svg("calendar-N5-flip-tile", b)

# C6 date pin
b = '<rect width="512" height="512" fill="url(#bg)"/>'
b += '<rect x="104" y="166" width="304" height="262" rx="34" fill="#A99CF0" opacity="0.6" transform="translate(0 12)"/>'
b += '<rect x="104" y="166" width="304" height="262" rx="34" fill="#FFFFFF"/>'
b += '<path fill="#6C5CE7" d="M104,214 V200 Q104,166 138,166 H374 Q408,166 408,200 V214Z"/>'
for r in range(3):
    for c in range(4):
        x, y = 156 + c * 66, 262 + r * 54
        b += f'<rect x="{x-18}" y="{y-15}" width="36" height="30" rx="8" fill="#E4E0FA"/>'
b += '<ellipse cx="288" cy="318" rx="26" ry="8" fill="#6C5CE7" opacity="0.35"/>'
b += '<path fill="#FF5A5F" d="M288,316 C276,282 232,254 232,206 A56,56 0 1,1 344,206 C344,254 300,282 288,316Z"/>'
b += '<circle cx="288" cy="206" r="22" fill="#FFFFFF"/>'
svg("calendar-N6-date-pin", b, lin("bg", "#EEEAFF", "#CBC2FF"))
print(sorted(os.listdir(OUT)))
