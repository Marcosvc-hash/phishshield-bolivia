# Medición del sistema completo (reglas + IA): antes y después de la Etapa 2

Fecha: 2026-12-07. Script: `ia/medir_sistema.py` (manda cada URL a `POST /api/analisis`, como un usuario).
Backend contra `phishshield_qa`, IA 1.0.0 encendida (umbral 0,5527). Resultados por URL en
`sistema_base.csv` (antes) y `sistema_final.csv` (después).

Conjunto: `bolivia.csv` (26 oficiales + 18 ataques), `bolivia_legitimos_fuera_lista_blanca.csv`
(36 legítimas) y 10 casos difíciles. "Detectada" = veredicto sospechoso o phishing. `bit.ly/3abcd`
no se cuenta en las métricas: un acortador no es phishing por sí mismo. Un error 400 cuenta como
no detectada (o como verdadero negativo si era legítima).

## Totales

| | Antes | Después |
|---|---|---|
| Ataques detectados | 20 de 26 | **26 de 26** |
| Falsos positivos (de 63 legítimas) | 0 | **0** |
| Errores 400 | 3 | 0 |
| Precisión | 1,000 | 1,000 |
| Recall | 0,769 | **1,000** |

Las 63 legítimas tienen el mismo veredicto y el mismo puntaje antes y después.

**Cuidado al citar el recall de 1,000:** las reglas nuevas se diseñaron mirando estos casos, así
que el conjunto no es independiente. Sirve para comprobar que cada cambio hace lo que promete y que
no rompe las legítimas, no para estimar el recall en el mundo real.

## Los 10 casos difíciles

| URL | Antes | Después | Qué lo detecta ahora |
|---|---|---|---|
| `https://bancounion.netlify.app/login` | sospechoso 49,07 | phishing 100 | `URL_HOSTING_MARCA` 50 + typosquatting 45 + ruta 10 + IA 40 |
| `https://tigo-money-premio.blogspot.com` | **seguro 39,40** | phishing 100 | `URL_HOSTING_MARCA` 50 + typosquatting 45 + IA 40 |
| `https://sites.google.com/view/bnb-bancaonline` | **seguro 36,96** | phishing 90 | `URL_HOSTING_MARCA` 50 (marca en la ruta) + IA 40 |
| `https://bnb.com.bo@evil-site.com/login` | **seguro 10** | sospechoso 55 | `URL_USERINFO` 45 + ruta 10 |
| `https://bit.ly/3abcd` | seguro 23,94 | seguro 38,94 | `URL_ACORTADOR` 15 (aviso) + IA 23,94 |
| `http://3232235777/login` | sospechoso 57,71 | sospechoso 48 | `URL_IP_LITERAL` 30 (IP decimal = 192.168.1.1); la IA ya no se consulta, como con toda IP |
| `https://bnЬ.com.bo/login` (Ь cirílica) | **error 400** | phishing 90 | `URL_HOMOGLIFO` 40 + ruta 10 + IA 40 |
| `https://xn--bn-2rb.com.bo` | **seguro 39,51** | phishing 80 | `URL_HOMOGLIFO` 40 + IA 40 |
| `bnb.com.bo/login` (sin esquema, oficial) | **error 400** | seguro 10 | se antepone `https://`; lista blanca |
| `bnb-bo-seguro.com` (sin esquema) | **error 400** | phishing 100 | se antepone `https://`; lista negra 70 + typosquatting 45 |

## Decisión sobre el peso de la IA

Se compararon con el motor real (prueba temporal sin commitear, probabilidades reales del modelo)
cuatro variantes, sobre 124 URL legítimas (las 63 y sus variantes con `/login`):

| Variante | Ataques detectados | FP con la lista blanca real | FP si la lista blanca estuviera vacía |
|---|---|---|---|
| peso 40 (antes) | 20 | 0 | 0 |
| peso 45 | 23 | 0 | 0 |
| peso 50 | 23 | 0 | 3 (`bg.com.bo/login` y 2 rutas más) |
| **40 + piso: probabilidad ≥ 0,90 aporta al menos 40** | 23 | 0 | 0 |

Se eligió **peso 40 con piso**. Detecta lo mismo que 45 y 50, y es la que menos acerca a las
legítimas al umbral: solo actúa cuando el modelo está muy seguro. Con peso 45, un sitio legítimo no
verificado con probabilidad 0,70 y `/login` suma 41,5 (falso positivo); con el piso suma 38.
`bg.com.bo` (probabilidad 0,63) muestra que existen sitios bolivianos legítimos sobre el umbral:
hoy no se ven porque están en la lista blanca.

## Cómo repetirla

```powershell
# backend contra phishshield_qa (backend\herramientas\levantar-backend-qa.ps1) e IA en 8000
cd ia
.\.venv\Scripts\python.exe medir_sistema.py --fase <nombre>
```

Cada URL lleva `m=<fase>-<fecha>` en la query: así la caché de 24 h no devuelve la medición
anterior, y las filas se pueden encontrar en la base. Las reglas solo miran el host y la ruta, así
que la marca no cambia el puntaje.
