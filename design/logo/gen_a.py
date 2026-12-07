"""Refinements of logo option A. Renders logo-a-refined.png."""
import pathlib
HERE = pathlib.Path(__file__).parent
FONT = (HERE.parent.parent / "app/src/main/res/font/outfit_variable.ttf").resolve().as_uri()
INK = "#1B1B1F"; YEL = "#F4C542"; RED = "#E2504E"; RED_D = "#B93A3A"; PAGE = "#F4F5FB"; TEAL = "#12A58A"; TEAL_D = "#0C7F6A"

def book(sw, lines=True, y0=0, scale=1.0):
    t = f'translate(256 {256+y0}) scale({scale}) translate(-256 -256)'
    l = ""
    if lines:
        for i, y in enumerate([262, 292, 322]):
            l += f'<path d="M{170} {y+ (0 if i else 0)}q34-6 66 8M{276} {y+8}q32-14 66-8" stroke="#C9CDE0" stroke-width="10" stroke-linecap="round" fill="none"/>'
    return f'''<g transform="{t}">
    <path d="M96 206h320a18 18 0 0 1 18 18v170a18 18 0 0 1-18 18H292c-14 0-24 6-36 20-12-14-22-20-36-20H96a18 18 0 0 1-18-18V224a18 18 0 0 1 18-18z" fill="{RED}" stroke="{INK}" stroke-width="{sw}" stroke-linejoin="round"/>
    <path d="M90 372h332" stroke="{RED_D}" stroke-width="0"/>
    <path d="M256 236c-32-30-76-42-122-40v182c46-2 90 10 122 40z" fill="{PAGE}" stroke="{INK}" stroke-width="{sw}" stroke-linejoin="round"/>
    <path d="M256 236c32-30 76-42 122-40v182c-46-2-90 10-122 40z" fill="{PAGE}" stroke="{INK}" stroke-width="{sw}" stroke-linejoin="round"/>
    {l}
    <path d="M256 236v182" stroke="{INK}" stroke-width="{sw}" stroke-linecap="round"/></g>'''

def tag(sw, w=280, h=92, y=96, fs=62, text=INK, fill=TEAL, spark=False):
    x = 256 - w / 2; r = 22
    sp = ""
    if spark:
        sp = f'<path transform="translate({x+w-4} {y+4}) scale(.42)" d="M0-62c8 30 22 46 52 56-30 10-44 26-52 56-8-30-22-46-52-56 30-10 44-26 52-56z" fill="#FFF6D6" stroke="{INK}" stroke-width="{sw/0.42*0.8:.0f}" stroke-linejoin="round"/>'
    return f'''<path d="M{x+r} {y}h{w-2*r}a{r} {r} 0 0 1 {r} {r}v{h-2*r}a{r} {r} 0 0 1-{r} {r}h-{w-2*r}a{r} {r} 0 0 1-{r}-{r}v-{h-2*r}a{r} {r} 0 0 1 {r}-{r}z" fill="{fill}" stroke="{INK}" stroke-width="{sw}" stroke-linejoin="round"/>
    <text x="256" y="{y + h/2 + fs*0.36:.0f}" text-anchor="middle" font-family="Outfit" font-weight="800" font-size="{fs}" textLength="{w-56}" lengthAdjust="spacingAndGlyphs" fill="{text}">FORGE</text>{sp}'''

def bg(shape, fill=YEL):
    if shape == "circle": return f'<circle cx="256" cy="256" r="248" fill="{fill}"/>'
    if shape == "squircle": return f'<path d="M256 8C440 8 504 72 504 256S440 504 256 504 8 440 8 256 72 8 256 8z" fill="{fill}"/>'
    return f'<rect x="8" y="8" width="496" height="496" rx="110" fill="{fill}"/>'

V = {
    "A1 · Refined": ("Rounder book with page lines; the FORGE banner floats just above the pages.",
        lambda s, small=False: bg(s) + book(14, lines=False, y0=18) + tag(14, y=98)),
    "A2 · Big tag": ("Wide floating banner, smaller book: FORGE reads best on the home screen.",
        lambda s, small=False: bg(s) + book(16, lines=False, y0=34, scale=.9) + tag(16, w=360, h=112, y=86, fs=84)),
    "A3 · Spark": ("A1 with white lettering on deeper teal and a small forge spark on the corner.",
        lambda s, small=False: bg(s) + book(14, lines=False, y0=18) + tag(14, y=90, fill=TEAL_D, text="#FFFFFF", spark=True)),
}

def svg(inner, size): return f'<svg width="{size}" height="{size}" viewBox="0 0 512 512">{inner}</svg>'
def themed(fn):
    """Android 13+ themed icon: one tint on a tonal disc (strokes and the tag in the tint, FORGE cut out)."""
    tint, disc = "#D7DDFF", "#2E3561"
    inner = fn("circle", True).replace(bg("circle"), "")
    for c in (YEL, RED, RED_D, PAGE):
        inner = inner.replace(f'fill="{c}"', 'fill="none"')
    inner = inner.replace(f'fill="{TEAL}"', f'fill="{tint}"').replace(f'fill="{TEAL_D}"', f'fill="{tint}"')
    inner = inner.replace(f'fill="{INK}">FORGE', f'fill="{disc}">FORGE').replace('fill="#FFFFFF">FORGE', f'fill="{disc}">FORGE')
    inner = inner.replace(f'stroke="{INK}"', f'stroke="{tint}"').replace('fill="#FFF6D6"', f'fill="{tint}"').replace('#C9CDE0', 'none')
    return f'<svg width="56" height="56" viewBox="0 0 512 512"><circle cx="256" cy="256" r="256" fill="{disc}"/><g transform="translate(66 66) scale(.74)">{inner}</g></svg>'

cards = ""
for name, (note, fn) in V.items():
    shapes = "".join(f'<div class="sh">{svg(fn(s), 96)}<span>{s}</span></div>' for s in ["circle", "squircle", "rounded"])
    home = (f'<div class="app"><div class="dot" style="background:#4C8BF5"></div><span>App</span></div>'
            f'<div class="app">{svg(fn("circle", True), 56)}<span>EpubForge</span></div>'
            f'<div class="app">{themed(fn)}<span>Themed</span></div>'
            f'<div class="app"><div class="dot" style="background:#34A853"></div><span>App</span></div>')
    cards += f'''<div class="card"><div class="name">{name}</div>{svg(fn("circle"), 300)}<div class="note">{note}</div>
      <div class="shapes">{shapes}</div><div class="home">{home}</div>
      <div class="sizes">{svg(fn("circle", True), 48)}{svg(fn("circle", True), 32)}{svg(fn("circle", True), 24)}<span>48 · 32 · 24 px</span></div></div>'''

html = f'''<!doctype html><html><head><meta charset="utf-8"><style>@font-face{{font-family:Outfit;src:url("{FONT}")}}
body{{margin:0;padding:28px;background:#5f6470;font-family:Outfit,sans-serif}} h1{{color:#fff;font-weight:600;font-size:22px;margin:0 0 18px}}
.row{{display:flex;gap:22px}} .card{{width:380px;background:#F3F4F9;border-radius:24px;padding:22px;box-sizing:border-box;display:flex;flex-direction:column;align-items:center}}
.name{{font-size:20px;font-weight:700;color:#151A2E;align-self:flex-start;margin-bottom:12px}}
.note{{font-size:14px;color:#555B72;margin:14px 0;line-height:1.35;min-height:40px;align-self:flex-start}}
.shapes{{display:flex;gap:14px;margin-bottom:14px}} .sh{{display:flex;flex-direction:column;align-items:center;font-size:11px;color:#555B72;gap:4px}}
.home{{width:100%;box-sizing:border-box;display:flex;justify-content:space-around;padding:16px 8px 12px;border-radius:20px;background:linear-gradient(160deg,#1d2a4a,#4b2f5e)}}
.app{{display:flex;flex-direction:column;align-items:center;gap:6px;color:#fff;font-size:11px;width:64px}} .dot{{width:56px;height:56px;border-radius:99px;opacity:.85}}
.sizes{{display:flex;align-items:center;gap:14px;margin-top:14px;color:#555B72;font-size:12px;align-self:flex-start}}
</style></head><body><h1>EpubForge logo · option A refined</h1><div class="row">{cards}</div></body></html>'''
(HERE / "logo-a-refined.html").write_text(html)
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b = p.chromium.launch(); pg = b.new_page(viewport={"width": 1280, "height": 800}, device_scale_factor=1.5)
    pg.goto((HERE / "logo-a-refined.html").as_uri()); pg.wait_for_timeout(300)
    pg.screenshot(path=str(HERE / "logo-a-refined.png"), full_page=True); b.close()
