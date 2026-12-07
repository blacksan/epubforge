"""Option A1 (banner floating just above the book) in six display fonts. Renders logo-a1-fonts.png."""
import pathlib, sys
HERE = pathlib.Path(__file__).parent
sys.path.insert(0, str(HERE))
import gen_a as A  # noqa: E402  (re-renders logo-a-refined.png as a side effect)
F = pathlib.Path("/home/claude/fonts")
FONTS = [  # (label, css family, file, weight, note)
    ("Fredoka Bold", "Fredoka", "fontsource-fredoka-5.3.1/package/files/fredoka-latin-700-normal.woff2", 700, "Soft, rounded letters; friendly, matches the rounded book."),
    ("Lilita One", "Lilita", "fontsource-lilita-one-5.3.1/package/files/lilita-one-latin-400-normal.woff2", 400, "Bold poster lettering, slightly condensed; punchy."),
    ("Alfa Slab One", "Alfa", "fontsource-alfa-slab-one-5.3.1/package/files/alfa-slab-one-latin-400-normal.woff2", 400, "Heavy slab serif: bookish and blacksmith-strong."),
    ("Bungee", "Bungee", "fontsource-bungee-5.3.1/package/files/bungee-latin-400-normal.woff2", 400, "Square signage letters; reads well very small."),
    ("Righteous", "Righteous", "fontsource-righteous-5.3.1/package/files/righteous-latin-400-normal.woff2", 400, "Retro geometric; lighter strokes, stylish."),
    ("Bricolage Grotesque", "Bricolage", "fontsource-bricolage-grotesque-5.3.1/package/files/bricolage-grotesque-latin-800-normal.woff2", 800, "Modern grotesque with quirky details; crisp."),
]
faces = "".join(f'@font-face{{font-family:Logo{fam};src:url("{(F / path).as_uri()}");font-weight:{w}}}' for _, fam, path, w, _ in FONTS)

SIZE = {"Fredoka": 68, "Lilita": 74, "Alfa": 56, "Bungee": 60, "Righteous": 64, "Bricolage": 62}

def icon(fam, w, size, small=False):
    inner = A.bg("circle") + A.book(14, lines=False, y0=18) + A.tag(14, y=98)
    inner = inner.replace('font-family="Outfit" font-weight="800"', f'font-family="Logo{fam}" font-weight="{w}"')
    inner = inner.replace('lengthAdjust="spacingAndGlyphs"', 'lengthAdjust="spacing"').replace('font-size="62"', f'font-size="{SIZE.get(fam, 62)}"')
    return f'<svg width="{size}" height="{size}" viewBox="0 0 512 512">{inner}</svg>'

cards = "".join(f'''<div class="card"><div class="name">{label}</div>{icon(fam, w, 260)}<div class="word" style="font-family:Logo{fam};font-weight:{w}">FORGE</div><div class="note">{note}</div>
  <div class="sizes">{icon(fam, w, 56, True)}{icon(fam, w, 40, True)}{icon(fam, w, 28, True)}<span>56 · 40 · 28 px</span></div></div>''' for label, fam, _, w, note in FONTS)
html = f'''<!doctype html><html><head><meta charset="utf-8"><style>{faces}@font-face{{font-family:Outfit;src:url("{A.FONT}")}}
body{{margin:0;padding:28px;background:#5f6470;font-family:Outfit,sans-serif}} h1{{color:#fff;font-weight:600;font-size:22px;margin:0 0 18px}}
.grid{{display:grid;grid-template-columns:repeat(3,320px);gap:22px}} .card{{background:#F3F4F9;border-radius:24px;padding:20px;display:flex;flex-direction:column;align-items:center}}
.name{{font-size:19px;font-weight:700;color:#151A2E;align-self:flex-start;margin-bottom:10px}} .note{{font-size:14px;color:#555B72;margin:12px 0;align-self:flex-start}}
.word{{font-size:44px;color:#151A2E;margin-top:10px;letter-spacing:1px}} .sizes{{display:flex;align-items:center;gap:14px;color:#555B72;font-size:12px;align-self:flex-start}}</style></head>
<body><h1>Option A1 · font choices (banner 8 px above the book)</h1><div class="grid">{cards}</div></body></html>'''
(HERE / "logo-a1-fonts.html").write_text(html)
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b = p.chromium.launch(); pg = b.new_page(viewport={"width": 1080, "height": 800}, device_scale_factor=1.5)
    pg.goto((HERE / "logo-a1-fonts.html").as_uri())
    for _, fam, _, w, _ in FONTS:
        ok = pg.evaluate(f"document.fonts.load('{w} 40px Logo{fam}').then(f => f.length)")
        print(fam, "loaded" if ok else "MISSING")
    pg.reload(); pg.evaluate("document.fonts.ready.then(() => 1)"); pg.wait_for_timeout(800)
    pg.screenshot(path=str(HERE / "logo-a1-fonts.png"), full_page=True); b.close()
