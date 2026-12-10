"""Enmarca capturas crudas para Google Play: fondo azul, título, subtítulo y el teléfono.
Uso: python3 frame_capturas.py <carpeta_raw> <carpeta_salida> <es|en>"""
import sys, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

TITLES = {
 'es': [("¿Quién está en tu WiFi?", "Mira cada equipo conectado, en segundos"),
        ("Tu red de un vistazo", "Quién está en línea y si tu WiFi está protegido"),
        ("¿Tu red es segura?", "Puntaje de seguridad y por qué va lento"),
        ("Mide tu Internet", "Bajada, subida y latencia. Gratis"),
        ("Sabe quién entra y sale", "Cada conexión y desconexión, con su hora"),
        ("Elige el mejor canal", "Premium"),
        ("Mapa de tu red en vivo", "Premium"),
        ("Encuentra las zonas sin señal", "Premium")],
 'en': [("Who's on your WiFi?", "See every connected device in seconds"),
        ("Your network at a glance", "Who's online and whether your WiFi is protected"),
        ("Is your network safe?", "Security score and why it's slow"),
        ("Test your Internet", "Download, upload and latency. Free"),
        ("Know who comes and goes", "Every connection and disconnection, with its time"),
        ("Pick the best channel", "Premium"),
        ("Live network map", "Premium"),
        ("Find the dead zones", "Premium")],
}
W, H = 1080, 1920
FONT_B = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"
FONT_M = "/usr/share/fonts/opentype/inter/Inter-Medium.otf"

def background():
    bg = Image.new("RGB", (W, H))
    px = bg.load()
    for y in range(H):
        for x in range(W):
            t = min(1.0, (x / W) * 0.55 + (1 - y / H) * 0.45)
            px[x, y] = (int(6 + 4 * t), int(14 + 36 * t), int(38 + 100 * t))
    return bg

def fit(draw, text, path, size, maxw):
    while size > 30:
        f = ImageFont.truetype(path, size)
        if draw.textlength(text, font=f) <= maxw: return f
        size -= 2
    return ImageFont.truetype(path, size)

def frame(src, dst, title, sub, bg):
    img = bg.copy(); d = ImageDraw.Draw(img)
    ft = fit(d, title, FONT_B, 84, W - 120)
    d.text((W / 2, 180), title, font=ft, fill=(255, 255, 255), anchor="mm")
    fs = fit(d, sub, FONT_M, 44, W - 140)
    gold = sub.lower() == "premium"
    d.text((W / 2, 265), sub, font=fs, fill=(224, 169, 59) if gold else (138, 180, 248), anchor="mm")
    shot = Image.open(src).convert("RGB")
    # Quita la barra de estado del teléfono (hora, batería…), como en las capturas anteriores
    bar = int(shot.height * 0.045)
    shot = shot.crop((0, bar, shot.width, shot.height))
    pw = 880; ph = int(shot.height * pw / shot.width)
    shot = shot.resize((pw, ph), Image.LANCZOS)
    top = 460
    # Recorta lo que no entra (la captura sigue hacia abajo, como en las anteriores)
    shot = shot.crop((0, 0, pw, min(ph, H - top + 60)))
    r = 56
    mask = Image.new("L", shot.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, shot.width, shot.height + r), r, fill=255)
    # Sombra y borde del "teléfono"
    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(((W - pw) // 2 - 4, top - 4, (W + pw) // 2 + 4, H + 100), r + 4, fill=(0, 0, 0, 150))
    shadow = shadow.filter(ImageFilter.GaussianBlur(24))
    img = Image.alpha_composite(img.convert("RGBA"), shadow)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle(((W - pw) // 2 - 4, top - 4, (W + pw) // 2 + 4, H + 100), r + 4, fill=(30, 38, 60))
    img.paste(shot, ((W - pw) // 2, top), mask)
    img.convert("RGB").save(dst, optimize=True)

def main():
    raw, out, lang = sys.argv[1], sys.argv[2], sys.argv[3]
    os.makedirs(out, exist_ok=True)
    bg = background()
    for i, (t, s) in enumerate(TITLES[lang], 1):
        src = os.path.join(raw, f"{i:02d}.png")
        if not os.path.exists(src):
            src = os.path.join(raw, f"{i:02d}.jpg")
        if not os.path.exists(src):
            print("falta", i); continue
        frame(src, os.path.join(out, f"{i:02d}.png"), t, s, bg); print("ok", i)

if __name__ == "__main__":
    main()
