"""Draws Folio's art with the Codex CLI image tool.

Codex saves images into ~/.codex/generated_images/<session>/; the newest image of the session named in
the run's output is copied to art/sheets/<id>.png. Present sheets are skipped. Jobs run 4 at a time.

    python tools/gen_art.py               # everything missing
    python tools/gen_art.py elder shelf   # only these
"""
import re
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "art" / "sheets"
GEN = Path.home() / ".codex" / "generated_images"

HEAD = "Use your image generation tool to create ONE image. Do nothing else (no file copying, no code).\n\n"

STYLE = (
    "Style: a warm painterly gouache illustration like a fine 1950s European storybook or a hand-painted classic animated film: "
    "soft brush texture, gentle lamplight, rich but MUTED and faded palette (oxblood, bottle green, ochre, plum, tobacco brown, "
    "old ivory paper, a little dull gold), never neon, never candy-bright, never glossy 3D. "
    "Drawn by a skilled human illustrator, calm and believable, not a cartoon mascot and not a generated-looking picture. "
    "IMPORTANT for cutting out: every figure has a clean continuous dark outline and the paint stays strictly inside it; "
    "no splashes, no glow, no ground shadow, no floor, no background texture."
)

GRID = (
    "Layout: 3 columns x 2 rows of equal square cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. "
    "One figure per cell, centred, about 75% of the cell, with clear margin; nothing touches the cell borders. "
    "No text, no letters, no numbers, no grid lines, no frames, nothing else in the picture."
)

LIVING = (
    "It is a LIVING BOOK: a real old book standing upright, with two simple, soft, expressive eyes painted on the front cover "
    "(like a gentle storybook creature). It has NO arms, NO legs, NO hands, NO nose; it 'speaks' only by opening its cover a little "
    "so the pages show like a mouth. Its ribbon bookmark hangs out at the bottom like a little tail. No title, no letters on the cover or spine."
)

FRAMES = """1) calm and friendly, standing upright, three-quarter view, eyes open, soft smile hinted by a slightly parted cover
2) delighted: cover flung half open, a few pages fluttering, eyes happily closed in a smile
3) eating: cover open wide, a single loose sheet of paper with a few handwritten lines is being drawn into its pages
4) asleep: closed, leaning slightly to one side, eyes shut peacefully, a tiny dust of sleep
5) remembering: cover a little open, one old yellowed page sticks out from the pages towards the viewer, eyes wide and warm
6) sulking and hungry: looking thin and droopy, leaning, eyes half-lidded, ribbon hanging limp"""

BOOKS = {
    "elder": "a very old, thick, heavy tome bound in worn oxblood leather with dull brass corner pieces and a brass clasp, raised bands on the spine, "
             "gilded page edges faded with age; wise, kind and slow, like a grandfather",
    "wander": "a travel journal bound in scuffed tan leather with a wrapping leather strap and a small brass buckle, a couple of faded paper luggage labels "
              "(blank, no letters) glued on the cover, pages swollen with tucked-in tickets; curious and restless",
    "ledger": "a tall narrow accountant's ledger with a bottle-green cloth cover, a reinforced red leather spine and corners, a little round pair of "
              "wire spectacles resting on its cover above the eyes; grumbly, punctual, secretly caring",
    "dream": "a small slim album of verse bound in plum velvet with a thin gilt border, a dried flower pressed under the clasp, a silk ribbon bookmark; "
             "dreamy, shy and tender",
    "cook": "a plump, chunky recipe book with a cream cloth cover in a faded red check pattern, a couple of small tea and jam stains, slightly bulging pages; "
            "cheerful, generous, motherly",
    "pocket": "a small black pocket notebook with rounded corners and a thin elastic band around it, a short pencil tucked into the band; "
              "quick, lively, a little cheeky, the youngest of the family",
}


def book(key):
    return HEAD + f"""Image: a character sheet of one living book for a cosy app where living books keep their owner's notes: {BOOKS[key]}.
{LIVING}
{STYLE}
{GRID}
Cells, left to right, top to bottom:
{FRAMES}
The SAME book with the same colours, size and markings in every cell."""


SCENE = (
    "Style: a warm painterly gouache illustration like a hand-painted background of a classic animated film: soft brush texture, "
    "believable lamplight and depth, muted faded palette (tobacco brown, oxblood, bottle green, ochre, old ivory, dull gold). "
    "Calm and quiet. Nothing random added for decoration: no swirls, no sparkles, no rays, not every surface decorated."
)

BGS = {
    "shelf": HEAD + f"""Image: a background for a calm mobile app screen, portrait 9:16, filling the whole image edge to edge (no frame, no border).
Scene: a cosy old study at evening, seen straight from the front. In the middle of the picture there is ONE long, wide, EMPTY dark wooden bookshelf board running across the whole width at about 55% of the height, with nothing standing on it (books will be placed there later); a second empty shelf board lower at about 85% of the height. Above, a dark green wallpapered wall with a small round window at the top right showing a deep blue dusk and a crescent moon; a brass desk lamp hanging from the top left edge throws a warm pool of light onto the upper shelf. A small inkwell with a quill at the far right end of the upper shelf.
{SCENE}
No books on the shelves, no people, no animals, no text, no letters.""",
    "desk": HEAD + f"""Image: a background for a calm mobile app screen, portrait 9:16, filling the whole image edge to edge.
Scene: an old dark walnut writing desk seen straight from above, lit by warm lamplight from the top that fades to soft darkness at the edges. The whole CENTRE of the picture is a calm, almost plain wooden desk surface (an open book will be laid on it later). Near the edges only: a few loose dried leaves at the bottom left, the corner of a brass ruler at the top right, a couple of scattered pencil shavings.
{SCENE}
No book, no paper in the centre, no people, no text.""",
    "night": HEAD + f"""Image: a background for a calm mobile app screen, portrait 9:16, filling the whole image edge to edge.
Scene: a quiet reading nook at night: a deep window seat seen from inside, tall window with small panes showing a dark blue sky and a few faint lit windows of an old town far away, a dim candle on the sill. The lower two thirds of the picture are a calm, softly lit dark space with almost no detail (text will be shown over it).
{SCENE} Deep blue and warm amber, low contrast.
No people, no animals, no books, no text.""",
}

VIGNETTES1 = ["a steaming cup of tea on a saucer", "a small rain cloud with slanting rain", "a bicycle",
              "a sleeping cat curled up", "a far mountain range with one peak", "a little tram",
              "two cups of coffee side by side", "an open umbrella", "a sprig of lilac",
              "a lit candle", "a paper boat", "a crescent moon with a small star"]
VIGNETTES2 = ["a small house with a lit window", "a pile of three books", "an old film camera",
              "a guitar", "a bowl of soup with a spoon", "a pine tree", "a folded letter with a seal",
              "a little sailing boat on a wave", "an old brass key", "a hot-air balloon",
              "a pair of walking boots", "a bunch of cherries"]


def vignettes(items, n):
    listed = "\n".join(f"{i + 1}) {t}" for i, t in enumerate(items))
    return HEAD + f"""Image: a sheet of twelve small margin drawings ("marginalia") that grow in the margins of a handwritten notebook in a cosy app.
Style: like small spot drawings an illustrator sketches in the margin of an old diary: fine sepia-brown ink line with light cross-hatching, touched with a FEW soft muted watercolour accents (oxblood, bottle green, ochre, slate blue), lots of white paper inside the drawing, delicate and charming, drawn by a skilled human hand. These are plain things: NO faces, NO eyes on any object.
Layout: 4 columns x 3 rows of equal square cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. One drawing per cell, centred, about 70% of the cell, with clear margin; no text, no letters, no numbers, no grid lines, no frames, no paper background.
Drawings in order (left to right, top to bottom):
{listed}"""


TOOLS = ["a goose quill pen", "a small round watercolour brush", "an old small photograph with paper photo-corners",
         "a small paper ticket stub with a torn edge (blank, no letters)", "a small brass ear trumpet (an old hearing horn)", "a red-and-blue pencil",
         "a sheet of three little round stickers", "a glass inkwell half full of dark ink", "a brass magnifying glass",
         "a silk ribbon bookmark", "a red wax seal", "a small iron key",
         "a small open spell book with a faint glowing circle drawn on the page", "a thin accountant's ledger", "a bookplate label with a simple tree drawing (no letters)",
         "a small brass compass"]


def tools(items=None, rows=4):
    listed = "\n".join(f"{i + 1}) {t}" for i, t in enumerate(items or TOOLS))
    return HEAD + f"""Image: a sheet of small interface icons for a cosy app about living books, painted like tiny spot illustrations.
Style: bold, simple, instantly readable at a very small size (32 pixels): ONE object per icon, big clear silhouette, strong dark-brown outline, flat soft gouache fill in a muted palette (oxblood, bottle green, ochre, plum, warm brown, dull gold), very little inner detail, no background, no shadow, no ground.
These are objects: NO faces and NO eyes on any object. No text, no letters, no numbers anywhere.
Layout: 4 columns x {rows} rows of equal square cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. One icon per cell, centred, about 70% of the cell, with clear margin; no grid lines.
Icons in order (left to right, top to bottom):
{listed}"""


STICKERS = ["a pressed yellow buttercup", "an old postage stamp with perforated edges showing a tiny lighthouse (no letters)",
            "a pale blue butterfly", "a single grey-and-white feather", "a red maple leaf", "a small round tin badge with a fox head",
            "a sprig of dried lavender", "a little ceramic tile with a blue bird", "a cinema ticket half (blank, no letters)",
            "a small swallow in flight", "a four-leaf clover", "a slice of lemon"]


STICKER_SETS = {
    "st_home": ["a steaming cup of tea on a saucer", "a lit candle in a small brass holder", "a knitted red mitten", "an old iron house key",
                "a potted red geranium", "a round copper teapot", "a sleeping ginger cat curled up", "a pair of warm felt slippers",
                "a small table lamp with a fringed shade", "a jar of honey with a wooden dipper", "a cinnamon bun", "a wool ball with knitting needles"],
    "st_food": ["a golden croissant", "a ripe strawberry", "a slice of layered cake with cream", "a cup of coffee with foam", "a pair of red cherries",
                "a wedge of cheese", "a round rye loaf of bread", "a green apple", "a jar of raspberry jam with a cloth lid", "an ice cream cone",
                "a pretzel", "a bowl of dumplings"],
    "st_road": ["an old leather suitcase", "a train ticket stub (blank, no letters)", "a brass compass", "a folded paper plane", "a hot-air balloon",
                "a small sailboat", "a fragment of an old map", "a vintage film camera", "a bicycle", "a canvas tent", "a steam locomotive", "a postcard with a stamp (no letters)"],
    "st_sky": ["a warm sun", "a crescent moon", "a five-pointed golden star", "a fluffy cloud", "a rain cloud with drops", "a snowflake",
               "a rainbow", "a closed umbrella with a cane handle", "a comet", "a small lightning bolt", "a sprig of wind-blown leaves", "a night sky round patch with stars"],
    "st_fest": ["a wrapped gift box with a ribbon", "a little birthday cake with candles", "a red heart", "a glass christmas bauble", "a fir sprig with a pine cone",
                "a red balloon on a string", "two clinking champagne glasses", "a paper crown", "a sparkler", "a bunch of tulips", "a party cracker", "a medal with a ribbon"],
}


def sticker_sheet(items, what):
    listed = "\n".join(f"{i + 1}) {t}" for i, t in enumerate(items))
    return HEAD + f"""Image: a sheet of twelve vintage scrapbook stickers ({what}) for a cosy notebook app, like old paper scraps and ephemera glued into a diary.
Style: painterly gouache, muted faded palette (oxblood, bottle green, ochre, plum, tobacco brown, old ivory, a little dull gold), never neon, never candy-bright, never glossy 3D. Each sticker has a thin white paper die-cut border around it like a real sticker. Delicate, charming, drawn by a skilled human illustrator. No faces on objects (animals may have their natural faces).
Layout: 4 columns x 3 rows of equal square cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. One sticker per cell, centred, about 70% of the cell, with clear margin; no text, no letters, no numbers, no grid lines.
Stickers in order (left to right, top to bottom):
{listed}"""


def stickers():
    listed = "\n".join(f"{i + 1}) {t}" for i, t in enumerate(STICKERS))
    return HEAD + f"""Image: a sheet of twelve vintage scrapbook stickers for a cosy notebook app, like old paper scraps and ephemera glued into a diary.
Style: painterly gouache, muted faded palette, each sticker has a thin white paper die-cut border around it like a real sticker. Delicate, charming, drawn by a skilled human illustrator. No faces on objects.
Layout: 4 columns x 3 rows of equal square cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. One sticker per cell, centred, about 70% of the cell, with clear margin; no text, no letters, no numbers, no grid lines.
Stickers in order (left to right, top to bottom):
{listed}"""


PHOTOS = ["a snowy evening street of an old town with warm lit shop windows",
          "a café window with rain drops, a cup of cocoa on the sill",
          "a calm sea at sunset with a small wooden pier",
          "a mountain trail in autumn with yellow birches",
          "a kitchen table with a fresh apple pie and an old teapot",
          "a sunny summer meadow by a dacha with a hammock between two apple trees"]


def photos():
    listed = "\n".join(f"{i + 1}) {t}" for i, t in enumerate(PHOTOS))
    return HEAD + f"""Image: six small amateur snapshots taken on an old film camera, for sample content in a notebook app.
Style: believable real photographs, soft film grain, slightly faded warm colours, natural light, everyday and unposed, no people's faces visible.
Layout: 3 columns x 2 rows of equal SQUARE photos filling the whole image edge to edge, separated by thin straight pure white gaps; no borders, no text, no dates, no watermarks.
Photos in order (left to right, top to bottom):
{listed}"""


JOBS = {k: book(k) for k in BOOKS}
JOBS["photos"] = photos()
JOBS.update(BGS)
JOBS["vign1"] = vignettes(VIGNETTES1, 1)
JOBS["vign2"] = vignettes(VIGNETTES2, 2)
JOBS["tools"] = tools()
MARKERS = ["a fat old-fashioned highlighter: a short thick round wooden holder with a broad flat chisel felt tip soaked in translucent golden-yellow ink, cap off",
           "a broad flat reed pen with a wide chisel nib dripping translucent golden-yellow ink, and one short bold yellow highlight stroke under it",
           "a thick stick of soft golden-yellow wax crayon in a brass holder, with one short broad translucent yellow stroke beside it",
           "a flat broad brush with golden-yellow paint on its tip and one short broad translucent yellow stroke beside it"]
JOBS["marker"] = HEAD + f"""Image: a sheet of four alternative versions of ONE small interface icon meaning "highlight text with a marker" for a cosy app about living books, painted like tiny spot illustrations.
Style: bold, simple, instantly readable at a very small size (32 pixels): big clear silhouette set diagonally (tip to the lower left), strong dark-brown outline, flat soft gouache fill, muted palette with ONE clear warm golden-yellow accent for the ink, very little inner detail, no background, no shadow, no ground.
No faces, no eyes, no text, no letters anywhere.
Layout: 2 columns x 2 rows of equal square cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. One icon per cell, centred, about 70% of the cell, with clear margin; no grid lines.
Icons in order:
""" + "\n".join(f"{i + 1}) {t}" for i, t in enumerate(MARKERS))
JOBS["stickers"] = stickers()
CARD_ICONS = ["an open book lying flat with pages fanning", "a vintage postcard with a postage stamp and a wavy postmark (no letters)",
              "a scrapbook page with a pasted photo corner, a ticket and a ribbon", "a calligraphy dip-pen nib beside a small swatch of patterned paper",
              "a goose quill writing on a curling sheet of paper", "a blank brass name tag on a short loop of string",
              "a small bookplate shield with a sprig of leaves (no letters)", "a tiny candle in a brass holder with a calm flame",
              "a small red heart tied with a thin ribbon", "a curved bookbinder's needle with red thread",
              "a small brass hourglass", "a neat stack of loose paper pages tied with twine"]
JOBS["cardicons"] = tools(CARD_ICONS, 3)
for _k, _w in (("st_home", "home and cosiness"), ("st_food", "food and treats"), ("st_road", "travel"), ("st_sky", "sky and weather"), ("st_fest", "celebrations")):
    JOBS[_k] = sticker_sheet(STICKER_SETS[_k], _w)


# ---------------- book interiors (wave 2) ----------------
PAPER_STYLE = ("A flat, straight-on scan of ONE blank notebook page filling the whole image edge to edge, portrait 2:3, no book, no desk, no hands, no perspective. "
               "The large centre of the page stays calm and light so text can be printed over it; decoration only near the edges. "
               "Muted, faded, believable materials, like a real old page photographed in soft daylight. No text, no letters, no numbers, no handwriting anywhere.")
PAPERS = {
    "elder": "very old ivory vellum page with soft foxing spots and slightly darker aged edges, a thin faded gold-and-oxblood ruled double border running around the page about 5% from the edge, tiny gold corner flourishes",
    "wander": "a travel journal page of warm kraft-brown paper with a very faint printed old map (coastlines and dotted routes, pale) only in the lower right corner and the top left corner, a soft coffee-cup ring stain near one edge, slightly crinkled",
    "ledger": "an old accountant's ledger page: pale cream-green paper ruled with thin faded blue-grey horizontal lines across the whole page and two thin red vertical margin lines near the left edge and one near the right edge",
    "dream": "a deckle-edged page of soft lilac-tinted handmade cotton paper with a very pale watercolour wash of rose and lavender fading in from the top right corner and the bottom left corner, a few tiny pressed petals in one corner",
    "pocket": "a small pocket notebook page of off-white paper with a pale grey-blue square grid, rounded corners, a slight crease, a faint pencil smudge near the bottom",
    "cook": "an old recipe card page of cream paper with a faded red gingham checked border band around the edges, one small butter stain and a faint flour dusting near a corner",
}
for k, d in PAPERS.items():
    JOBS["paper_" + k] = HEAD + f"Image: {d}.\n{PAPER_STYLE}"

HEADS = ["an elegant illuminated-manuscript headpiece: thin gold vine scrolls with small oxblood and green leaves growing symmetrically out of a central gold rosette",
         "a travel-journal headpiece: a small compass rose in the centre with a dashed route line running left and right, ending in a tiny paper plane on one side and a little flag on the other",
         "an accountant's headpiece: a straight double rule in bottle green with a small oval rubber-stamp shape (blank inside) in the centre",
         "a delicate floral headpiece: a thin trailing vine of wild roses, forget-me-nots and lavender sprigs, symmetrical, airy",
         "a doodled headpiece drawn quickly in pencil and one red pen: a wavy line with a few stars, a little arrow and a small spiral",
         "a kitchen headpiece: crossed wooden spoons in the centre with sprigs of wheat and rosemary spreading to both sides"]
JOBS["heads"] = HEAD + f"""Image: a sheet of six wide decorative headpieces (horizontal page ornaments placed above a chapter title) for a cosy notebook app.
{STYLE.replace('every figure has', 'every ornament has')}
Layout: 2 columns x 3 rows of equal wide cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. One ornament per cell: a long, low horizontal ornament about 85% of the cell width and only about 30% of the cell height, centred, clear margin; no text, no letters, no grid lines.
Ornaments in order (left to right, top to bottom):
""" + "\n".join(f"{i + 1}) {t}" for i, t in enumerate(HEADS))

FRONT = ["a lit candle in a brass holder beside a tall stack of old leather books and a pair of round spectacles",
         "an unfolded old map with a dotted route, a little steam train crossing it and a compass lying on it",
         "a wooden abacus, an inkwell with a dip pen and a neat stack of receipts on a spike",
         "a crescent moon above a few sleepy old-town rooftops and chimneys, a paper kite caught on one chimney",
         "a busy little street corner with a tram stop sign (blank), a lamp post and a bench, drawn small and lively",
         "a kitchen table with a steaming pie, a teapot, a jar of jam and a rolling pin"]
JOBS["frontis"] = HEAD + f"""Image: a sheet of six frontispiece vignettes (a small picture on a book's title page) for a cosy notebook app.
{STYLE}
Each vignette is a small self-contained scene with a soft oval or irregular vignette edge that fades into the background colour; no frame lines.
{GRID}
Scenes in order:
""" + "\n".join(f"{i + 1}) {t}" for i, t in enumerate(FRONT))

DECO = ["a strip of mustard-yellow washi paper tape, slightly translucent, torn ends", "a strip of sage-green washi paper tape, torn ends",
        "a strip of dusty-rose washi paper tape with tiny white dots, torn ends", "a strip of pale blue-grey washi paper tape with thin stripes, torn ends",
        "a brass paper clip", "a small black binder clip", "a bow tied from brown twine", "a torn scrap of squared notebook paper (blank)",
        "a pressed fern frond", "a small dried pink rose", "a single dark-brown leather photo corner", "a round gold foil seal with a scalloped edge (blank)",
        "a small manila luggage tag with a loop of string (blank)", "a gold silk bookmark tassel", "a small pressed blue forget-me-not flower", "a small faded tram ticket (blank, no letters)"]
JOBS["deco"] = HEAD + f"""Image: a sheet of sixteen scrapbook bits used to decorate notebook pages in a cosy app.
{STYLE}
These are plain objects: NO faces, NO eyes. No text, no letters, no numbers anywhere.
Layout: 4 columns x 4 rows of equal square cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. One object per cell, centred, about 75% of the cell, clear margin; no grid lines.
Objects in order (left to right, top to bottom):
""" + "\n".join(f"{i + 1}) {t}" for i, t in enumerate(DECO))

INIT = ["an illuminated manuscript initial frame: a square of burnished gold leaf edged with oxblood, with green and blue vine tendrils curling around its outside",
        "a travel initial frame: a square postage-stamp shape with perforated edges and a faint wavy postmark across one corner",
        "a ledger initial frame: a neat square box drawn with a double green rule and small red corner ticks",
        "a romantic initial frame: a small square wreath of wild roses and lavender",
        "a doodle initial frame: a square drawn quickly in pencil, slightly wobbly, with a red pen scribble shading in one corner",
        "a kitchen initial frame: a square of red gingham cloth with a lace edge"]
JOBS["initials"] = HEAD + f"""Image: a sheet of six decorative square frames for drop-cap initials in a notebook app. The CENTRE of every frame is an EMPTY flat light cream square (a letter will be placed there later): no letter, no text inside.
{STYLE.replace('every figure has', 'every frame has')}
{GRID}
Frames in order:
""" + "\n".join(f"{i + 1}) {t}" for i, t in enumerate(INIT))

ENDS = ["classic marbled endpaper in oxblood, gold and dark green, Turkish stone pattern", "a printed endpaper of faded old world-map fragments in sepia and blue",
        "a bottle-green and cream combed marbled paper, fine nonpareil pattern", "a soft plum and lavender marbled paper with gentle peacock swirls",
        "a black and grey speckled endpaper with tiny white flecks", "a cream endpaper printed with a small repeating pattern of red cherries and green leaves"]
JOBS["endpapers"] = HEAD + """Image: six square swatches of decorative book endpapers, each a flat straight-on scan of paper.
Muted, faded, believable materials, like real old book endpapers. No text, no letters.
Layout: 3 columns x 2 rows of equal SQUARE swatches filling the whole image edge to edge, separated by thin straight pure white gaps; no borders.
Swatches in order (left to right, top to bottom):
""" + "\n".join(f"{i + 1}) {t}" for i, t in enumerate(ENDS))


# ---------------- UI kit (wave 3) ----------------
UI = ["a small wooden wall bookshelf with five old books of different colours standing on it",
      "a goose quill pen standing upright in a small round glass inkwell with dark ink",
      "a wooden spool wound with bright red thread, a loose end curling",
      "a brass chamberstick with a lit candle, small warm flame",
      "the same brass chamberstick with a snuffed candle and a thin curl of grey smoke",
      "a blank rectangular brass nameplate with two small screws, slightly worn",
      "a manicule: a small hand drawn in old engraving style with a lace cuff, index finger pointing LEFT",
      "a round brass bezel ring with a dark green leather centre (empty)",
      "a small brass hand bell",
      "an oval gilt picture frame with an empty cream centre",
      "a curling blank parchment banner ribbon, horizontal, with forked ends",
      "a red wax seal pressed with a small tree"]
JOBS["ui"] = HEAD + f"""Image: a sheet of twelve interface objects for a cosy app about living books, painted like small storybook spot illustrations.
{STYLE}
These are plain objects: NO faces, NO eyes. No text, no letters, no numbers anywhere.
Layout: 4 columns x 3 rows of equal square cells on ONE flat, solid, perfectly uniform pure magenta (#FF00FF) background. One object per cell, centred, about 75% of the cell, clear margin; no grid lines.
Objects in order (left to right, top to bottom):
""" + "\n".join(f"{i + 1}) {t}" for i, t in enumerate(UI))

JOBS["dock"] = HEAD + f"""Image: ONE very wide, low object for the bottom menu bar of a cosy app about living books: a long horizontal ledge of dark polished walnut wood, front view, with gently carved rounded scroll ends on the left and right, a thin inlaid brass strip along the top edge and small brass corner caps. The object is about 5 times wider than tall, centred, filling about 95% of the image width. The front face is calm and plain so icons can be placed on it.
{STYLE}
Background: ONE flat, solid, perfectly uniform pure magenta (#FF00FF) colour around the object. No text, nothing else in the picture."""


def image_of(output):
    m = re.search(r"session id:\s*([0-9a-f-]+)", output)
    if not m:
        return None
    pngs = sorted((GEN / m.group(1)).glob("*.png"), key=lambda p: p.stat().st_mtime)
    return pngs[-1] if pngs else None


def run(name):
    dst = OUT / f"{name}.png"
    if dst.exists():
        print("skip", name, flush=True)
        return
    cmd = [shutil.which("codex.cmd") or shutil.which("codex") or "codex", "exec", "--skip-git-repo-check", "--sandbox", "read-only", "-"]
    r = None
    for _ in range(2):
        r = subprocess.run(cmd, input=JOBS[name], text=True, encoding="utf-8", errors="replace", capture_output=True, cwd=str(ROOT))
        p = image_of((r.stdout or "") + (r.stderr or ""))
        if p is not None:
            shutil.copy(p, dst)
            print("ok", name, flush=True)
            return
    print("FAIL", name, (r.stdout or "")[-300:], (r.stderr or "")[-300:], flush=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    want = sys.argv[1:]
    names = [k for k in JOBS if k in want] if want else list(JOBS)
    with ThreadPoolExecutor(4) as ex:
        list(ex.map(run, names))


if __name__ == "__main__":
    main()
