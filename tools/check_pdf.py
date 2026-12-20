"""Compare an actual Android-exported PDF to its page rendering using independent PDFium."""
from pathlib import Path
from PIL import Image, ImageChops, ImageOps
import pypdfium2 as pdfium

root = Path("app/build")
with pdfium.PdfDocument(root/"searchable.pdf") as doc:
    page = doc[0]
    assert "Searchable note" in page.get_textpage().get_text_bounded()
    actual = page.render(scale=1000/page.get_width()).to_pil().convert("RGB")
expected = Image.open(root/"expected.png").convert("RGB")
assert abs(actual.height - expected.height) <= 2
assert abs(actual.width - expected.width) <= 1

def ink(img, bounds):
    return ImageOps.grayscale(img.crop(bounds)).point(lambda p: 255 if p < 200 else 0)

# Compare the rule position and length independently of text antialiasing.
area = (0, 220, 1000, 400)
a, b = [ink(im, area) for im in (actual, expected)]
assert a.getbbox() and b.getbbox()
assert max(abs(i-j) for i,j in zip(a.getbbox(),b.getbbox())) <= 2
assert ImageChops.difference(a,b).histogram()[255] < 550
# Android and PDF use different typefaces. Compare their baselines and left origin.
a,b = [ink(im, (0,0,1000,220)).getbbox() for im in (actual, expected)]
assert a and b and abs(a[0]-b[0]) <= 4 and abs(a[3]-b[3]) <= 6
print("Selectable PDF text, baseline and vector stroke match the Android fixture.")
