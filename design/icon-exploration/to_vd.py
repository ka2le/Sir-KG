"""Convert the simple SVG subset used by the icon generators into an Android adaptive-icon foreground.
Art (512x512) is fitted into the central 72dp of the 108dp canvas, the same way Sir Knote's launcher does it."""
import re, sys, xml.etree.ElementTree as ET

def argb(c):
    c = c.strip()
    if c.lower() == "none": return None
    if re.fullmatch(r"#[0-9a-fA-F]{6}", c): return "#FF" + c[1:].upper()
    raise ValueError(c)

def rect_d(x, y, w, h, rx):
    rx = min(rx, w/2, h/2)
    if rx <= 0: return f"M{x:g},{y:g}H{x+w:g}V{y+h:g}H{x:g}Z"
    return (f"M{x+rx:g},{y:g}H{x+w-rx:g}A{rx:g},{rx:g} 0 0 1 {x+w:g},{y+rx:g}V{y+h-rx:g}"
            f"A{rx:g},{rx:g} 0 0 1 {x+w-rx:g},{y+h:g}H{x+rx:g}A{rx:g},{rx:g} 0 0 1 {x:g},{y+h-rx:g}"
            f"V{y+rx:g}A{rx:g},{rx:g} 0 0 1 {x+rx:g},{y:g}Z")

def circle_d(cx, cy, r):
    return f"M{cx-r:g},{cy:g}A{r:g},{r:g} 0 1 0 {cx+r:g},{cy:g}A{r:g},{r:g} 0 1 0 {cx-r:g},{cy:g}Z"

def elements(svg_text):
    root = ET.fromstring(svg_text)
    out = []
    for el in root.iter():
        tag = el.tag.split("}")[-1]
        a = el.attrib
        f = lambda k, d=0.0: float(a.get(k, d))
        if tag == "rect":   d = rect_d(f("x"), f("y"), f("width"), f("height"), f("rx"))
        elif tag == "circle": d = circle_d(f("cx"), f("cy"), f("r"))
        elif tag == "path": d = a["d"]
        else: continue
        unsupported = set(a) - {"x", "y", "width", "height", "rx", "cx", "cy", "r", "d", "fill", "stroke",
                                "stroke-width", "stroke-linecap", "stroke-linejoin", "fill-rule"}
        assert not unsupported, unsupported
        out.append(dict(d=d, fill=argb(a.get("fill", "#000000")), stroke=argb(a["stroke"]) if "stroke" in a else None,
                        sw=a.get("stroke-width"), cap=a.get("stroke-linecap"), join=a.get("stroke-linejoin"),
                        evenodd=a.get("fill-rule") == "evenodd"))
    return out

def to_vd(els, comment):
    L = ['<?xml version="1.0" encoding="utf-8"?>', f"<!-- {comment} -->",
         '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
         '    android:width="108dp" android:height="108dp"',
         '    android:viewportWidth="768" android:viewportHeight="768">',
         '    <!-- 512-unit art centred in the 768-unit canvas = the launcher\'s visible 72dp. -->',
         '    <group android:translateX="128" android:translateY="128">',
         '        <clip-path android:pathData="M0,0H512V512H0Z" />']
    for e in els:
        attrs = []
        if e["fill"]: attrs.append(f'android:fillColor="{e["fill"]}"')
        if e["evenodd"]: attrs.append('android:fillType="evenOdd"')
        if e["stroke"]:
            attrs.append(f'android:strokeColor="{e["stroke"]}"')
            attrs.append(f'android:strokeWidth="{e["sw"] or 1}"')
            if e["cap"]: attrs.append(f'android:strokeLineCap="{e["cap"]}"')
            if e["join"]: attrs.append(f'android:strokeLineJoin="{e["join"]}"')
        attrs.append(f'android:pathData="{e["d"]}"')
        L.append("        <path " + " ".join(attrs) + " />")
    L += ["    </group>", "</vector>", ""]
    return "\n".join(L)

def to_check_svg(els):
    """Same paths back as SVG, to diff against the source render."""
    s = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">'
    for e in els:
        a = f'd="{e["d"]}" fill="{("#" + e["fill"][3:]) if e["fill"] else "none"}"'
        if e["evenodd"]: a += ' fill-rule="evenodd"'
        if e["stroke"]:
            a += f' stroke="#{e["stroke"][3:]}" stroke-width="{e["sw"] or 1}"'
            if e["cap"]: a += f' stroke-linecap="{e["cap"]}"'
            if e["join"]: a += f' stroke-linejoin="{e["join"]}"'
        s += f"<path {a}/>"
    return s + "</svg>"

if __name__ == "__main__":
    src, out_vd, out_chk = sys.argv[1:4]
    els = elements(open(src).read())
    open(out_vd, "w").write(to_vd(els, "Sir Kg launcher art: D5 (round 7, blue medal). Source: design/icon-exploration/round-7-medal/training-D5-single-big.svg"))
    open(out_chk, "w").write(to_check_svg(els))
    print(len(els), "paths")
