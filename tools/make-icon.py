"""Draws the mod icon as 32x32 pixel art, scaled up to 256x256. Needs Pillow."""
from pathlib import Path
from PIL import Image

N = 32
img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
px = img.load()


def rect(x0, y0, x1, y1, color):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px[x, y] = color


def inside(x, y):
    """Rounded square, two pixels cut at each corner."""
    dx, dy = min(x, N - 1 - x), min(y, N - 1 - y)
    return dx + dy >= 3


# Dusk sky in bands
SKY = [(38, 32, 74, 255), (58, 42, 98, 255), (94, 58, 118, 255), (148, 82, 122, 255), (208, 120, 104, 255)]
for y in range(N):
    for x in range(N):
        px[x, y] = SKY[min(len(SKY) - 1, y * len(SKY) // 24)]

# Four rising bars, one per region
GOLD, LIGHT, SHADE = (255, 196, 61, 255), (255, 232, 150, 255), (201, 132, 30, 255)
for i, top in enumerate((15, 12, 8, 4)):
    x = 5 + i * 6
    rect(x, top, x + 3, 24, GOLD)
    rect(x, top, x + 3, top, LIGHT)
    rect(x + 3, top + 1, x + 3, 24, SHADE)

# Tall grass: blades (x of the tip, y of the tip), back row then front row
BACK, FRONT, EDGE = (30, 92, 58, 255), (58, 150, 72, 255), (122, 205, 98, 255)
rect(0, 21, 31, 31, BACK)
for x, top in ((1, 18), (5, 16), (9, 18), (13, 15), (18, 15), (22, 18), (26, 16), (30, 18)):
    for y in range(top, 23):
        w = (y - top) // 2
        rect(max(0, x - w), y, min(31, x + w), y, BACK)

# The eyes of something waiting in there
BODY, INNER = (26, 22, 46, 255), (112, 62, 104, 255)
HEAD = ((15, 11, 20), (16, 9, 22), (17, 8, 23), (18, 7, 24), (19, 7, 24), (20, 7, 24), (21, 7, 24), (22, 7, 24), (23, 7, 24), (24, 8, 23), (25, 8, 23), (26, 8, 23))
for y, x0, x1 in HEAD:
    rect(x0, y, x1, y, BODY)
for step, y in enumerate(range(9, 17)):  # ears, widening downwards
    w = (step + 1) // 2
    rect(8, y, 8 + w, y, BODY)
    rect(23 - w, y, 23, y, BODY)
    if step > 2:
        px[9, y] = px[22, y] = INNER
WHITE, RED = (255, 250, 235, 255), (222, 58, 62, 255)
for x in (10, 18):
    rect(x, 19, x + 3, 22, WHITE)
    rect(x + 1, 19, x + 2, 22, RED)
    px[x + 1, 19] = WHITE

rect(0, 28, 31, 31, FRONT)
for x, top in ((3, 22), (7, 24), (11, 26), (16, 25), (20, 26), (24, 24), (28, 22)):
    for y in range(top, 29):
        w = (y - top) // 2
        rect(max(0, x - w), y, min(31, x + w), y, FRONT)
        px[max(0, x - w), y] = EDGE

# Outline
for y in range(N):
    for x in range(N):
        if not inside(x, y):
            px[x, y] = (0, 0, 0, 0)
        elif any(not (0 <= a < N and 0 <= b < N) or not inside(a, b) for a, b in ((x-1, y), (x+1, y), (x, y-1), (x, y+1))):
            px[x, y] = (24, 20, 44, 255)

out = Path(__file__).parent.parent / "src/main/resources/assets/wildprogress/icon.png"
img.resize((256, 256), Image.NEAREST).save(out)
print(out)
