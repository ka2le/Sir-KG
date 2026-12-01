"""Round 7: five variations of C1 (round 6)."""
import os, io, contextlib, importlib.util
here = os.path.dirname(os.path.abspath(__file__))
def load(n):
    sp = importlib.util.spec_from_file_location(n, os.path.join(here, n + ".py")); m = importlib.util.module_from_spec(sp)
    with contextlib.redirect_stdout(io.StringIO()): sp.loader.exec_module(m)
    return m
g6 = load("gen6"); g5 = g6.g5
D, LAP, BLUE, PALE = g5.D, g5.LAP, g5.BLUE, g5.PALE
OUT = os.path.join(here, "svg7"); os.makedirs(OUT, exist_ok=True)
BOW, BY, WING, MC, MR, END = g6.BOW, g6.BY, g6.WING, g6.MC, g6.MR, g6.BAND_END
BOW_LOW = BY + 13 * BOW

def bands(ti, to, bi, bo):
    out = ""
    for s in (-1, 1):
        out += f'<path fill="{D}" d="M{256+s*ti},-2 L{256+s*to},-2 L{256+s*bo},{END} L{256+s*bi},{END}Z"/>'
        tm, bm = (ti+to)/2, (bi+bo)/2
        out += f'<path fill="{LAP}" d="M{256+s*(tm-6)},-2 L{256+s*(tm+6)},-2 L{256+s*(bm+4)},{END} L{256+s*(bm-4)},{END}Z"/>'
    return out

def medal(rings, ds):
    m = f'<circle cx="256" cy="{MC}" r="{MR}" fill="{PALE}" stroke="{D}" stroke-width="7"/>'
    if rings == 2:
        m += f'<circle cx="256" cy="{MC}" r="{MR-15}" fill="none" stroke="{D}" stroke-width="6"/>'
    return m + g5.dumbbell(256, MC, MR * ds, D)

def make(name, ti, to, bi, bo, rings=2, ds=0.45):
    gap = ti - (ti - bi) * (BOW_LOW + 2) / (END + 2) - WING
    assert gap >= 3, (name, gap)
    bow = g5.bowtie(BOW, BY).replace(f' stroke="{BLUE}" stroke-width="{1.4*BOW:.1f}" stroke-linejoin="round"', '')
    b = g6.torso() + bands(ti, to, bi, bo) + medal(rings, ds) + g5.jacket() + bow
    open(os.path.join(OUT, name + ".svg"), "w").write(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">{b}</svg>')
    print(f"{name}: band-to-wing clearance {gap:.1f}px")

# C1 for reference: ti=166, to=230, bi=6, bo=68, double ring, dumbbell 0.45
make("training-D1-closer-bands",  150, 214, 6, 68)                      # bands a bit closer together
make("training-D2-wide-start",    160, 262, 6, 60)                      # band wider at the neck, tapering
make("training-D3-big-dumbbell",  166, 230, 6, 68, rings=2, ds=0.56)    # bigger dumbbell, keeps double ring
make("training-D4-combo",         150, 244, 6, 62, rings=2, ds=0.56)    # closer + wider start + bigger dumbbell
make("training-D5-single-big",    150, 244, 6, 62, rings=1, ds=0.66)    # as D4, no inner ring, biggest dumbbell
