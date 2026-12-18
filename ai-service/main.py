import base64

from fastapi import Body, FastAPI, HTTPException

import analytics
import extractor
import filetext
import forecast
import routing

app = FastAPI(title="AI-сервіс логістичної системи")


@app.get("/health")
def health():
    return {"status": "ok", "ortools": routing.HAVE_ORTOOLS, "llm_enabled": extractor.USE_LLM}


@app.post("/extract")
def extract(payload: dict = Body(...)):
    text = payload.get("text", "")
    if not text.strip():
        raise HTTPException(status_code=400, detail="Порожній текст")
    return extractor.extract(text)


@app.post("/convert")
def convert(payload: dict = Body(...)):
    try:
        data = base64.b64decode(payload.get("content_base64", ""))
        return filetext.convert(payload.get("filename", ""), data)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))
    except Exception as e:                       # пошкоджений файл
        raise HTTPException(status_code=400, detail="Не вдалося прочитати файл: %s" % e)


@app.post("/forecast")
def make_forecast(payload: dict = Body(...)):
    try:
        return forecast.run(payload)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))


@app.post("/routes")
def make_routes(payload: dict = Body(...)):
    return routing.plan(payload)


@app.post("/analyze")
def analyze(payload: dict = Body(...)):
    try:
        return analytics.analyze(payload)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))


@app.post("/ask")
def ask(payload: dict = Body(...)):
    question = payload.get("question", "").strip()
    if not question or "facts" not in payload:
        raise HTTPException(status_code=400, detail="Потрібні question і facts")
    return analytics.answer(question, payload["facts"])
