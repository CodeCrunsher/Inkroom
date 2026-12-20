"""Host-only reproducible PDFium integration and golden tests. No user files."""
import hashlib
import io
import json
from pathlib import Path
import resource
import tempfile

import pypdfium2 as pdf
import pypdfium2.raw as raw
from pypdf import PdfReader, PdfWriter
from PIL import Image, ImageDraw, ImageChops
from reportlab.pdfgen.canvas import Canvas
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.utils import ImageReader
import reportlab

W, H = 612, 792
CASES = ["scan", "500-pages", "form", "password", "subset-font", "300-scans"]
PASSWORD = "fixture-only"
COLOR = (20, 100, 175)


def fixture(name, path):
    src = io.BytesIO()
    c = Canvas(src, pagesize=(W, H), invariant=True)
    if name in ("scan", "300-scans"):
        scan = Image.new("RGB", (1530, 1980), "#faf9f5")
        pen = ImageDraw.Draw(scan)
        for y in range(120, 1780, 46):
            pen.line((100, y, 1330 - y % 230, y), fill="#6d706a", width=6)
        image = ImageReader(scan)
    pages = {"500-pages": 500, "300-scans": 300}.get(name, 1)
    for i in range(pages):
        if name in ("scan", "300-scans"):
            if name == "300-scans":
                page_scan = scan.copy()
                ImageDraw.Draw(page_scan).text((100, 65), str(i), fill="black", font_size=26)
                image = ImageReader(page_scan)
            c.drawImage(image, 0, 0, W, H)
        else:
            if name == "subset-font":
                pdfmetrics.registerFont(TTFont("Vera", str(Path(reportlab.__file__).parent / "fonts/Vera.ttf")))
                c.setFont("Vera", 18)
            c.drawString(60, 700, "Field notes %d" % (i + 1))
            if name == "subset-font":
                c.drawString(60, 660, "café · Ångström · Ω")
            if name == "form":
                c.acroForm.textfield(name="review", value="Draft", x=60, y=600)
                c.acroForm.checkbox(name="approved", x=60, y=520, checked=True)
                c.acroForm.choice(name="team", x=60, y=450, options=["A", "B"], value="A")
                for x, value in [(60, "Yes"), (110, "No")]:
                    c.acroForm.radio(name="choice", value=value, x=x, y=390, selected=x == 60)
        c.showPage()
    c.save()
    if name == "password":
        writer = PdfWriter(clone_from=PdfReader(src))
        writer.encrypt(PASSWORD)
        writer.write(str(path))
    else:
        path.write_bytes(src.getvalue())
    return pages


def render(page, **kwargs):
    bitmap = page.render(**kwargs)
    try:
        return bitmap.to_pil().convert("RGB").copy()
    finally:
        bitmap.close()


def text(page):
    t = page.get_textpage()
    try:
        return t.get_text_bounded()
    finally:
        t.close()


def insert(page):
    # Public PDFium path API, coordinates in PDF points from bottom left.
    path = raw.FPDFPageObj_CreateNewPath(80, 80)
    assert path
    assert raw.FPDFPath_LineTo(path, 220, 80)
    assert raw.FPDFPath_LineTo(path, 240, 100)
    assert raw.FPDFPageObj_SetStrokeColor(path, *COLOR, 255)
    assert raw.FPDFPageObj_SetStrokeWidth(path, 4.0)
    assert raw.FPDFPath_SetDrawMode(path, raw.FPDF_FILLMODE_NONE, 1)
    raw.FPDFPage_InsertObject(page, path)
    assert raw.FPDFPage_GenerateContent(page)


def fields(path):
    return {k: str(v.get("/V")) for k, v in PdfReader(path).get_fields().items()}


def check(name, root):
    src, out = root / (name + ".pdf"), root / (name + "-copy.pdf")
    count = fixture(name, src)
    digest = hashlib.sha256(src.read_bytes()).digest()
    password = PASSWORD if name == "password" else None
    if password:
        try:
            pdf.PdfDocument(src, password="wrong")
        except pdf.PdfiumError:
            pass
        else:
            raise AssertionError("Wrong password accepted")
    doc = pdf.PdfDocument(src, password=password)
    doc.init_forms()
    assert len(doc) == count
    for i in range(count):
        page = doc[i]
        tile = render(page, crop=(0, 0, W - 256, H - 256))
        assert tile.size == (256, 256)
        page.close()
    page = doc[count - 1]
    before, original_text = render(page), text(page)
    n = len(list(page.get_objects(filter=[raw.FPDF_PAGEOBJ_PATH])))
    insert(page)
    page.close()
    doc.save(out, flags=raw.FPDF_NO_INCREMENTAL)
    doc.close()
    assert digest == hashlib.sha256(src.read_bytes()).digest()
    if password:
        assert PdfReader(out).is_encrypted
    if name == "form":
        assert len(fields(src)) == 4 and fields(src) == fields(out)
    copy = pdf.PdfDocument(out, password=password)
    copy.init_forms()
    assert len(copy) == count
    page = copy[count - 1]
    assert len(list(page.get_objects(filter=[raw.FPDF_PAGEOBJ_PATH]))) == n + 1
    assert text(page) == original_text
    if name not in ("scan", "300-scans"):
        assert "Field notes" in original_text
    actual = render(page)
    # Independent raster oracle. Allow antialiasing only near the expected stroke.
    expected = before.copy()
    ImageDraw.Draw(expected).line([(80, H-81), (220, H-81), (240, H-101)], fill=COLOR, width=4)
    diff = ImageChops.difference(expected, actual)
    changed = sum(max(px) > 32 for px in diff.get_flattened_data())
    assert changed < 375, (name, changed)
    assert max(abs(a-b) for a, b in zip(actual.getpixel((130, H-80)), COLOR)) <= 2
    diff.paste((0, 0, 0), (76, H-104, 245, H-76))
    assert diff.getbbox() is None, (name, diff.getbbox())
    page.close()
    copy.close()
    return dict(fixture=name, pages=count, delta_bytes=out.stat().st_size-src.stat().st_size, golden_diff_pixels=changed)


if __name__ == "__main__":
    results = []
    with tempfile.TemporaryDirectory() as temp:
        for case in CASES:
            results.append(check(case, Path(temp)))
        try:
            pdf.PdfDocument(b"%PDF-1.7\ntruncated")
        except pdf.PdfiumError:
            pass
        else:
            raise AssertionError("Malformed PDF accepted")
    print(json.dumps(dict(pdfium=str(pdf.PDFIUM_INFO), cases=results, malformed_rejected=True,
                          host_peak_rss_kib=resource.getrusage(resource.RUSAGE_SELF).ru_maxrss), indent=2))
