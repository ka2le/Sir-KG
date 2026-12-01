"""Round 6: start from B5 (round 5) — same tux shape (V tip 720) and big bowtie (3.6).
Bands sit wide enough apart that the bowtie fits between them without touching,
run deeper to a bigger medal; abs a bit bigger and partly covered by the tux."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
import importlib.util
spec = importlib.util.spec_from_file_location("g5", os.path.join(os.path.dirname(__file__), "gen5.py"))
g5 = importlib.util.module_from_spec(spec)
_out = g5.__dict__
import io, contextlib
with contextlib.redirect_stdout(io.StringIO()):
    spec.loader.exec_module(g5)      # reuses B5's helpers (also rewrites svg5, harmless)
D, LAP, BLUE, SHADE, LINE, PALE, ABS = g5.D, g5.LAP, g5.BLUE, g5.SHADE, g5.LINE, g5.PALE, g5.ABS
OUT = os.path.join(os.path.dirname(__file__), "svg6"); os.makedirs(OUT, exist_ok=True)

BOW = 3.6
BY = 18 + 13 * BOW                       # bowtie centre (same as B5)
WING = 23 * BOW                          # half-span of the wings = 83px
MC, MR = 300, 88                         # bigger, deeper medal
BAND_END = 262                           # band ends hidden behind the medal

def torso():
    b = f'<rect width="512" height="512" fill="{BLUE}"/>'
    for s in (-1, 1):
        x0 = 256 + s*4
        b += (f'<path fill="{SHADE}" d="M{x0},100 C{256+s*70},84 {256+s*160},90 {256+s*270},122 '
              f'L{256+s*270},232 C{256+s*170},264 {256+s*90},268 {x0},252 Z"/>')
        b += (f'<path fill="none" stroke="{LINE}" stroke-width="6" stroke-linecap="round" '
              f'd="M{256+s*270},232 C{256+s*170},264 {256+s*90},268 {x0},252"/>')
    for y, w, h in ((398, 94, 78), (484, 90, 78)):     # run under the lapels and off the bottom
        for s in (-1, 1):
            x = 262 if s > 0 else 250 - w
            b += f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="28" fill="{ABS}"/>'
    return b

def bands(top_in, top_out, bot_in, bot_out):
    out = ""
    for s in (-1, 1):
        out += f'<path fill="{D}" d="M{256+s*top_in},-2 L{256+s*top_out},-2 L{256+s*bot_out},{BAND_END} L{256+s*bot_in},{BAND_END}Z"/>'
        tm, bm = (top_in+top_out)/2, (bot_in+bot_out)/2
        out += f'<path fill="{LAP}" d="M{256+s*(tm-6)},-2 L{256+s*(tm+6)},-2 L{256+s*(bm+4)},{BAND_END} L{256+s*(bm-4)},{BAND_END}Z"/>'
    return out

def inner_x(top_in, bot_in, y):
    return top_in - (top_in - bot_in) * (y + 2) / (BAND_END + 2)

TOP_IN, TOP_OUT, BOT_IN, BOT_OUT = 166, 230, 6, 68
gap = inner_x(TOP_IN, BOT_IN, BY + 13*BOW) - WING
print(f"clearance between band and wing tip at the bow's lowest point: {gap:.1f}px")
assert gap >= 8

b = torso() + bands(TOP_IN, TOP_OUT, BOT_IN, BOT_OUT) + g5.medal(MC, MR, 2) + g5.jacket() + g5.bowtie(BOW, BY).replace(f' stroke="{BLUE}" stroke-width="{1.4*BOW:.1f}" stroke-linejoin="round"', '')
open(os.path.join(OUT, "training-C1-wide-deep.svg"), "w").write(
    f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">{b}</svg>')
