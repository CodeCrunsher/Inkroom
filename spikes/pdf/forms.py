"""Exercise PDFium form events on the host, then save with a vector overlay."""
from pathlib import Path
import ctypes
import tempfile

from roundtrip import fixture, fields, insert, pdf, raw, render


def check(root):
    src = root / "original.pdf"
    out = root / "result.pdf"
    fixture("form", src)
    original = src.read_bytes()
    doc = pdf.PdfDocument(src)
    doc.init_forms()
    page, env = doc[0], doc.formenv
    assert raw.FORM_OnFocus(env, page, 0, 70, 610)
    assert raw.FORM_SelectAllText(env, page)
    data = (ctypes.c_ushort * 9)(*map(ord, "Reviewed"), 0)
    raw.FORM_ReplaceSelection(env, page, data)
    assert raw.FORM_ForceToKillFocus(env)
    for x, y in [(68, 528), (118, 398)]:  # checkbox, then second radio button
        raw.FORM_OnLButtonDown(env, page, 0, x, y)
        assert raw.FORM_OnLButtonUp(env, page, 0, x, y)
        raw.FORM_ForceToKillFocus(env)
    assert raw.FORM_OnFocus(env, page, 0, 70, 460)
    assert raw.FORM_OnKeyDown(env, page, 40, 0)  # Down in the choice field
    raw.FORM_OnKeyUp(env, page, 40, 0)
    raw.FORM_ForceToKillFocus(env)
    insert(page)
    golden = render(page)
    page.close()
    doc.save(out, flags=raw.FPDF_NO_INCREMENTAL)
    doc.close()
    assert src.read_bytes() == original
    assert fields(out) == dict(review="Reviewed", approved="/Off", choice="/No", team="B")
    reopened = pdf.PdfDocument(out)
    reopened.init_forms()
    page = reopened[0]
    assert render(page).tobytes() == golden.tobytes()
    page.close()
    reopened.close()
    print("Four field edits and ink survived export. Source unchanged. Reopened raster identical.")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as folder:
        check(Path(folder))
