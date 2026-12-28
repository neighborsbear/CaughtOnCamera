"""로고: 게임에서 찍은 장면(runTour -Plogo) 위에 뷰파인더 모서리와 이름을 얹는다. python3 tools/make_logo.py <Anton.ttf>"""
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W = 1600
# 도트가 뭉개지지 않게 먼저 정수 배로 키운다
shot = Image.open('run-tour/screenshots/logo-north48.png').convert('RGB').crop((110, 0, 830, 720))
img = shot.resize((2160, 2160), Image.NEAREST).resize((W, W), Image.LANCZOS)
draw = ImageDraw.Draw(img)

for x, dx in ((90, 1), (W - 90, -1)):
    for y, dy in ((90, 1), (W - 90, -1)):
        for ox, oy, color in ((8, 8, (20, 20, 20)), (0, 0, (255, 255, 255))):
            for a, b in (((x, y), (x + dx * 230, y + dy * 32)), ((x, y), (x + dx * 32, y + dy * 230))):
                draw.rectangle((min(a[0], b[0]) + ox, min(a[1], b[1]) + oy, max(a[0], b[0]) + ox, max(a[1], b[1]) + oy), fill=color)


def line(text, width, bottom, color):
    size = 10
    while ImageFont.truetype(sys.argv[1], size + 4).getbbox(text)[2] < width: size += 4
    font = ImageFont.truetype(sys.argv[1], size)
    x0, y0, x1, y1 = font.getbbox(text)
    at = ((W - (x1 - x0)) / 2 - x0, bottom - y1)
    shade = Image.new('L', (W, W), 0)
    ImageDraw.Draw(shade).text((at[0], at[1] + 14), text, font=font, fill=230, stroke_width=16, stroke_fill=230)
    img.paste((8, 16, 30), (0, 0), shade.filter(ImageFilter.GaussianBlur(14)))
    ImageDraw.Draw(img).text(at, text, font=font, fill=color)
    return bottom - (y1 - y0)


top = line('CAUGHT', 780, 500, (255, 205, 60))
line('ON CAMERA', 980, 1500, (240, 240, 240))
img.resize((400, 400), Image.LANCZOS).save('src/main/resources/logo.png')
