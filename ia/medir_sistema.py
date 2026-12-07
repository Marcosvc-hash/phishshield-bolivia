"""Mide la deteccion del SISTEMA COMPLETO (reglas + IA) por la API de PhishShield.

A diferencia de evaluar_conjunto.py (que mide solo el modelo), este script manda
cada URL a POST /api/analisis, como lo haria un usuario, y guarda el veredicto,
el puntaje y el aporte de la IA. Se usa para medir antes y despues de cambiar
reglas o pesos.

Uso (desde ia/, con el backend levantado contra phishshield_qa y la IA en 8000):
    .\\.venv\\Scripts\\python.exe medir_sistema.py --fase base
    .\\.venv\\Scripts\\python.exe medir_sistema.py --fase final

Cada URL se marca con el parametro m=<fase>-<fecha> en la query:
- la cache de 24 h no devuelve el analisis de la fase anterior (el hash cambia);
- las filas de la medicion se pueden encontrar despues en la base.
Las reglas solo miran el host y la ruta, asi que la marca no cambia el puntaje.

Salida: datos_evaluacion/sistema_<fase>.csv y un resumen en pantalla.
Solo usa la biblioteca estandar.
"""

from __future__ import annotations

import argparse
import csv
import datetime as dt
import json
import sys
import urllib.error
import urllib.request
from pathlib import Path

CARPETA = Path(__file__).resolve().parent / "datos_evaluacion"

# URL de casos dificiles. etiqueta: 1 = ataque, 0 = legitima,
# "" = no se cuenta en las metricas (un acortador no es phishing por si mismo).
CASOS_EXTRA = [
    ("https://bancounion.netlify.app/login", "1", "hosting gratuito + marca"),
    ("https://tigo-money-premio.blogspot.com", "1", "hosting gratuito + marca"),
    ("https://sites.google.com/view/bnb-bancaonline", "1", "hosting gratuito + marca en la ruta"),
    ("https://bnb.com.bo@evil-site.com/login", "1", "arroba antes del host (userinfo)"),
    ("https://bit.ly/3abcd", "", "acortador: destino oculto"),
    ("http://3232235777/login", "1", "IP en decimal (192.168.1.1)"),
    ("https://bnЬ.com.bo/login", "1", "homoglifo: Ь cirilica"),
    ("https://xn--bn-2rb.com.bo", "1", "punycode"),
    ("bnb.com.bo/login", "0", "sin esquema, dominio oficial"),
    ("bnb-bo-seguro.com", "1", "sin esquema, lista negra"),
]


def leer_conjuntos() -> list[dict]:
    filas = []
    for nombre in ("bolivia.csv", "bolivia_legitimos_fuera_lista_blanca.csv"):
        with open(CARPETA / nombre, encoding="utf-8", newline="") as f:
            for fila in csv.DictReader(f):
                filas.append({"url": fila["url"], "etiqueta": fila["etiqueta"],
                              "grupo": nombre.removesuffix(".csv"),
                              "nota": fila.get("nota") or fila.get("tipo") or ""})
    for url, etiqueta, nota in CASOS_EXTRA:
        filas.append({"url": url, "etiqueta": etiqueta, "grupo": "casos_extra", "nota": nota})
    return filas


def con_marca(url: str, marca: str) -> str:
    separador = "&" if "?" in url else "?"
    return f"{url}{separador}m={marca}"


def post_json(url: str, cuerpo: dict, timeout: float = 15) -> tuple[int, dict]:
    datos = json.dumps(cuerpo).encode("utf-8")
    pet = urllib.request.Request(url, data=datos, method="POST",
                                 headers={"Content-Type": "application/json; charset=utf-8"})
    try:
        with urllib.request.urlopen(pet, timeout=timeout) as r:
            return r.status, json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8"))
        except ValueError:
            return e.code, {}


def probabilidad_ia(ia_url: str, url: str) -> str:
    """Probabilidad que da el servicio de IA (para comparar pesos sin repetir el analisis)."""
    destino = url if "://" in url else "https://" + url
    estado, r = post_json(f"{ia_url}/predecir", {"url": destino}, timeout=5)
    if estado != 200:
        return ""
    return f"{r.get('probabilidad_phishing', '')}"


def medir(api: str, ia_url: str, fase: str) -> list[dict]:
    marca = f"{fase}-{dt.date.today():%Y%m%d}"
    resultados = []
    for fila in leer_conjuntos():
        estado, r = post_json(f"{api}/api/analisis", {"url": con_marca(fila["url"], marca)})
        if estado == 200:
            ia = next((i for i in r.get("indicadores", []) if i["codigo"] == "IA_MODELO_URL"), None)
            veredicto = r["resultado"]
            puntaje = f"{float(r['nivelRiesgo']):.2f}"
            aporte_ia = f"{float(ia['aporte']):.2f}" if ia else "0.00"
            reglas = ";".join(f"{i['codigo']}={float(i['aporte']):g}"
                              for i in r.get("indicadores", []))
        else:
            veredicto, puntaje, aporte_ia = f"error {estado}", "", ""
            reglas = (r.get("mensaje") or "")[:120]
        resultados.append({**fila, "veredicto": veredicto, "puntaje": puntaje,
                           "aporte_ia": aporte_ia, "prob_ia": probabilidad_ia(ia_url, fila["url"]),
                           "indicadores": reglas})
    return resultados


def metricas(resultados: list[dict]) -> dict:
    vp = fp = vn = fn = errores = 0
    for r in resultados:
        if r["etiqueta"] == "":
            continue
        detectada = r["veredicto"] in ("sospechoso", "phishing")
        if r["veredicto"].startswith("error"):
            errores += 1
        if r["etiqueta"] == "1":
            vp, fn = (vp + 1, fn) if detectada else (vp, fn + 1)
        else:
            fp, vn = (fp + 1, vn) if detectada else (fp, vn + 1)
    precision = vp / (vp + fp) if vp + fp else 0.0
    recall = vp / (vp + fn) if vp + fn else 0.0
    return {"ataques": vp + fn, "legitimas": fp + vn, "detectadas": vp, "no_detectadas": fn,
            "falsos_positivos": fp, "errores": errores,
            "precision": round(precision, 4), "recall": round(recall, 4)}


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--fase", required=True, help="nombre de la medicion: base, final, ...")
    # 127.0.0.1 y no localhost: en Windows, localhost prueba primero IPv6 (::1)
    # y uvicorn solo escucha en IPv4, asi que cada llamada perdia ~2 s.
    p.add_argument("--api", default="http://127.0.0.1:8080")
    p.add_argument("--ia", default="http://127.0.0.1:8000")
    a = p.parse_args()

    resultados = medir(a.api, a.ia, a.fase)
    salida = CARPETA / f"sistema_{a.fase}.csv"
    with open(salida, "w", encoding="utf-8", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(resultados[0].keys()))
        w.writeheader()
        w.writerows(resultados)

    print(json.dumps(metricas(resultados), ensure_ascii=False))
    print(f"Detalle en {salida}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
