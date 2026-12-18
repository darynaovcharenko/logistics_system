import csv
import io
from datetime import date, datetime

CSV_HEADER = ["unit", "date", "item", "closing", "received", "consumed"]


def _cell(v):
    if v is None:
        return ""
    if isinstance(v, (datetime, date)):
        return v.strftime("%Y-%m-%d")
    if isinstance(v, float) and v.is_integer():
        return str(int(v))
    return str(v).strip()


def xlsx_to_csv(data: bytes) -> dict:
    from openpyxl import load_workbook
    wb = load_workbook(io.BytesIO(data), data_only=True, read_only=True)
    ws = wb.worksheets[0]                        
    rows = []
    for row in ws.iter_rows(values_only=True):
        cells = [_cell(c) for c in row]
        if any(cells):
            rows.append(cells)
    if len(rows) < 2:
        raise ValueError("Аркуш Excel порожній або містить лише заголовок")
    width = max(len(r) for r in rows)
    if width < 4:
        raise ValueError("В Excel потрібні колонки: підрозділ, дата, позиція, залишок (та за бажанням: отримано, витрачено)")
    out = io.StringIO()
    w = csv.writer(out, lineterminator="\n")
    w.writerow(CSV_HEADER)                      
    for r in rows[1:]:
        w.writerow((r + [""] * 6)[:6])
    return {"kind": "csv", "text": out.getvalue(),
            "note": "Excel: прочитано перший аркуш, %d рядків даних" % (len(rows) - 1)}


def docx_to_text(data: bytes) -> dict:
    from docx import Document
    doc = Document(io.BytesIO(data))
    lines = [p.text.strip() for p in doc.paragraphs if p.text.strip()]
    for table in doc.tables:                     
        for row in table.rows:
            cells = [c.text.strip() for c in row.cells]
            if any(cells):
                lines.append(": ".join(c for c in cells if c))
    if not lines:
        raise ValueError("У документі Word немає тексту")
    return {"kind": "text", "text": "\n".join(lines), "note": "Word: %d рядків тексту" % len(lines)}


def pdf_to_text(data: bytes) -> dict:
    import pdfplumber
    parts = []
    with pdfplumber.open(io.BytesIO(data)) as pdf:
        for page in pdf.pages:
            t = (page.extract_text() or "").strip()
            if t:
                parts.append(t)
        pages = len(pdf.pages)
    text = "\n".join(parts)
    if len(text) < 10:
        raise ValueError("У PDF немає текстового шару. "
                         "Розпізнавання зображень не підтримується - введіть звіт вручну або завантажте текстовий файл")
    return {"kind": "text", "text": text, "note": "PDF: %d стор." % pages}


def convert(filename: str, data: bytes) -> dict:
    name = (filename or "").lower()
    if name.endswith(".xlsx"):
        return xlsx_to_csv(data)
    if name.endswith(".docx"):
        return docx_to_text(data)
    if name.endswith(".pdf"):
        return pdf_to_text(data)
    raise ValueError("Непідтримуваний формат файлу: " + name)
