"""EpubForge logo options. Renders logo-options.png (big + launcher-size + themed monochrome previews)."""
import pathlib
HERE = pathlib.Path(__file__).parent
FONT = (HERE.parent.parent / "app/src/main/res/font/outfit_variable.ttf").resolve().as_uri()

def book(cover, page, line, sw=10, spine=None):
    # open book, viewBox 512; own geometry
    return f'''
    <path d="M100 196h312a16 16 0 0 1 16 16v178a16 16 0 0 1-16 16H290c-12 0-22 6-34 18-12-12-22-18-34-18H100a16 16 0 0 1-16-16V212a16 16 0 0 1 16-16z" fill="{cover}" stroke="{line}" stroke-width="{sw}" stroke-linejoin="round"/>
    <path d="M256 228c-30-28-70-40-112-38v176c42-2 82 10 112 38z" fill="{page}" stroke="{line}" stroke-width="{sw}" stroke-linejoin="round"/>
    <path d="M256 228c30-28 70-40 112-38v176c-42-2-82 10-112 38z" fill="{page}" stroke="{line}" stroke-width="{sw}" stroke-linejoin="round"/>
    <path d="M256 228v176" stroke="{spine or line}" stroke-width="{sw}" stroke-linecap="round"/>'''

def tag(fill, text_col, line, sw=10, w=250, y=118, label="FORGE", fs=50):
    x = 256 - w/2
    return f'''<path d="M{x+18} {y}h{w-36}a18 18 0 0 1 18 18v52a18 18 0 0 1-18 18h-{w/2-52}l-26 28-26-28h-{w/2-52}a18 18 0 0 1-18-18v-52a18 18 0 0 1 18-18z" fill="{fill}" stroke="{line}" stroke-width="{sw}" stroke-linejoin="round"/>
    <text x="256" y="{y+62}" text-anchor="middle" font-family="Outfit" font-weight="800" font-size="{fs}" letter-spacing="1" textLength="{w-48}" lengthAdjust="spacingAndGlyphs" fill="{text_col}">{label}</text>'''

def spark(col, cx=256, cy=196, s=1.0):
    return f'<path transform="translate({cx} {cy}) scale({s})" d="M0-62c8 30 22 46 52 56-30 10-44 26-52 56-8-30-22-46-52-56 30-10 44-26 52-56z" fill="{col}"/>'

OPTIONS = [
    ("A · Classic tag", "Your concept, redrawn: warm yellow disc, red cover, teal FORGE tag, bold outlines.",
     lambda: f'<circle cx="256" cy="256" r="240" fill="#F2C94C"/>' + book("#E35D5B", "#EEF1FA", "#1B1B1F") + tag("#11A88A", "#1B1B1F", "#1B1B1F")),
    ("B · App colours", "Matches the new app: indigo disc, soft pages, amber FORGE tag; no outlines (cleaner when small).",
     lambda: f'<circle cx="256" cy="256" r="240" fill="#3F51B5"/>' + book("#26338A", "#DDE1FF", "#26338A", sw=0, spine="#8FA2FF") + tag("#F4B43A", "#2B1A00", "#F4B43A", sw=0)),
    ("C · Ember", "Dark ink disc; the tag becomes a forge spark rising from the spine, FORGE set below the book.",
     lambda: f'<circle cx="256" cy="256" r="240" fill="#151A2E"/>' + book("#F4B43A", "#FFF4DC", "#151A2E", sw=0, spine="#E08A1E") + spark("#FF8A3D", 256, 150, 1.15)
            + '<text x="256" y="458" text-anchor="middle" font-family="Outfit" font-weight="800" font-size="40" letter-spacing="5" fill="#FFF4DC">FORGE</text>'),
    ("D · Tag only", "Bold FORGE tag over a simple book mark, largest text of the four: reads best on the home screen.",
     lambda: f'<circle cx="256" cy="256" r="240" fill="#11A88A"/>' + book("#0B6E5B", "#FFFFFF", "#0B6E5B", sw=0, spine="#11A88A") + tag("#FFFFFF", "#0B3D33", "#FFFFFF", sw=0, w=340, y=84, fs=74)),
]

def mono(svg):
    # Android 13+ themed icon preview: single tint on a tonal disc
    return svg

def svg(inner, size):
    return f'<svg width="{size}" height="{size}" viewBox="0 0 512 512" xmlns="http://www.w3.org/2000/svg">{inner}</svg>'

def themed(inner):
    # crude monochrome: wrap in a filter that maps to one tone
    return f'<svg width="56" height="56" viewBox="0 0 512 512"><defs><filter id="m"><feColorMatrix type="matrix" values="0 0 0 0 0.86  0 0 0 0 0.88  0 0 0 0 1  0.33 0.33 0.33 0 0"/></filter></defs><circle cx="256" cy="256" r="256" fill="#2B3266"/><g filter="url(#m)" transform="translate(56 56) scale(.78)">{inner}</g></svg>'

cards = ""
for name, note, f in OPTIONS:
    inner = f()
    others = ["#4C8BF5", "#34A853", "#EA4335", "#9C27B0"]
    home = "".join(f'<div class="app"><div class="dot" style="background:{c}"></div><span>App</span></div>' for c in others[:2])
    home += f'<div class="app">{svg(inner, 56)}<span>EpubForge</span></div>'
    home += "".join(f'<div class="app"><div class="dot" style="background:{c}"></div><span>App</span></div>' for c in others[2:3])
    cards += f'''<div class="card"><div class="name">{name}</div>{svg(inner, 280)}
      <div class="note">{note}</div>
      <div class="home">{home}</div>
      <div class="sizes">{svg(inner, 48)}{svg(inner, 32)}{svg(inner, 24)}<span>48 · 32 · 24 px</span></div></div>'''

html = f'''<!doctype html><html><head><meta charset="utf-8"><style>@font-face{{font-family:Outfit;src:url("{FONT}")}}
body{{margin:0;padding:28px;background:#5f6470;font-family:Outfit,sans-serif}} h1{{color:#fff;font-weight:600;font-size:22px;margin:0 0 18px}}
.row{{display:flex;gap:22px}} .card{{width:330px;background:#F3F4F9;border-radius:24px;padding:22px;box-sizing:border-box;display:flex;flex-direction:column;align-items:center}}
.name{{font-size:20px;font-weight:700;color:#151A2E;align-self:flex-start;margin-bottom:12px}}
.note{{font-size:14px;color:#555B72;margin:14px 0;line-height:1.35;min-height:57px}}
.home{{width:100%;box-sizing:border-box;display:flex;justify-content:space-around;padding:16px 8px 12px;border-radius:20px;background:linear-gradient(160deg,#1d2a4a,#4b2f5e)}}
.app{{display:flex;flex-direction:column;align-items:center;gap:6px;color:#fff;font-size:11px;width:64px}} .dot{{width:56px;height:56px;border-radius:99px;opacity:.85}}
.sizes{{display:flex;align-items:center;gap:14px;margin-top:14px;color:#555B72;font-size:12px;align-self:flex-start}}
</style></head><body><h1>EpubForge logo options</h1><div class="row">{cards}</div></body></html>'''
(HERE / "logo-options.html").write_text(html)
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b = p.chromium.launch(); pg = b.new_page(viewport={"width": 1440, "height": 800}, device_scale_factor=1.5)
    pg.goto((HERE / "logo-options.html").as_uri()); pg.wait_for_timeout(300)
    pg.screenshot(path=str(HERE / "logo-options.png"), full_page=True); b.close()
