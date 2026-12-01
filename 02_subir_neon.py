import csv
import json
import os
import re
import unicodedata
import urllib.error
import urllib.request
from collections import defaultdict
from pathlib import Path

import openpyxl


BASE_DIR = Path(__file__).resolve().parent
DATA_DIR = BASE_DIR / "src" / "main" / "resources" / "data"

COLUMNAS_IGNORADAS = {"NUM_CLASE", "MODULO", "EDIFICIO", "CATEGORIA"}
COLUMNAS_CONSERVADAS = [
    "COORDINADOR_CURSO",
    "COD_DOCENTE",
    "NOM_DOCENTE",
    "COD_CURSO",
    "CURSO",
    "CATALOGO",
    "CICLO",
    "SECCION",
    "CARRERA",
    "MODALIDAD",
    "TIPO_CLASE",
    "AFORO",
    "INSCRITOS",
    "GRADO",
    "DIA_CLASE",
    "HORA INICIO",
    "HORA FIN",
    "HORAS_PROG",
    "CLASE",
]

# Nombres y apellidos peruanos/latinoamericanos para > 10 millones de combinaciones únicas
PRIMEROS_NOMBRES = [
    "Alejandro", "Andrea", "Ángel", "Antony", "Ariana", "Brayan", "Camila", "Carlos",
    "Carmen", "César", "Christian", "Claudia", "Cristian", "Daniel", "Daniela", "David",
    "Diana", "Diego", "Edgar", "Eduardo", "Elena", "Erick", "Esteban", "Fabiola",
    "Fernando", "Fiorella", "Flavio", "Francisco", "Gabriel", "Gabriela", "Gianfranco", "Gino",
    "Gustavo", "Héctor", "Hugo", "Iván", "Jairo", "Javier", "Jean", "Jennifer",
    "Jesús", "Jhon", "Joao", "Johana", "Jonathan", "Jorge", "José", "Josué",
    "Juan", "Julio", "Karen", "Karina", "Katherine", "Kevin", "Kiara", "Laura",
    "Leonardo", "Leslie", "Liliana", "Lizbeth", "Lucero", "Lucía", "Luis", "Manuel",
    "Marco", "María", "Mariana", "Marisol", "Martín", "Mateo", "Mayra", "Melissa",
    "Miguel", "Milagros", "Mónica", "Natalia", "Nayeli", "Nicolás", "Noelia", "Omar",
    "Óscar", "Paola", "Patricia", "Paul", "Pedro", "Piero", "Rafael", "Raúl",
    "Renato", "Ricardo", "Roberto", "Rodrigo", "Romina", "Rosa", "Rosario", "Rubén",
    "Sandra", "Sebastián", "Sergio", "Sheyla", "Sofía", "Stefany", "Valeria", "Vanessa",
    "Víctor", "Viviana", "Walter", "Wendy", "Ximena", "Yerson", "Yolanda", "Yuliana",
]

SEGUNDOS_NOMBRES = [
    "Abigail", "Adrián", "Alonso", "Alberto", "Alejandra", "Alexander", "Alfonso", "Alicia",
    "América", "Andrés", "Antonio", "Arturo", "Augusto", "Beatriz", "Belén", "Benjamín",
    "Bruno", "Carolina", "Cecilia", "Celeste", "César", "Cristóbal", "Damián", "Darío",
    "Delia", "Edith", "Edu", "Efraín", "Elizabeth", "Elías", "Emilio", "Enrique",
    "Ernesto", "Esmeralda", "Estefanía", "Eugenio", "Evelyn", "Fabián", "Felipe", "Félix",
    "Fernanda", "Franco", "Gerardo", "Germán", "Gloria", "Gonzalo", "Graciela", "Guadalupe",
    "Guillermo", "Hernán", "Humberto", "Ignacio", "Inés", "Irene", "Isabel", "Ismael",
    "Ivonne", "Jacqueline", "Jaime", "Jazmín", "Joaquín", "Joel", "Joselyn", "Judith",
    "Juliana", "Katia", "Kelly", "Leticia", "Lisbeth", "Lorena", "Lourdes", "Luciano",
    "Magaly", "Marcelo", "Margarita", "Mariela", "Marlon", "Mauricio", "Mercedes", "Mirella",
    "Miriam", "Nadia", "Nancy", "Néstor", "Nilda", "Noemí", "Octavio", "Olga",
    "Orlando", "Pamela", "Patricio", "Paula", "Pilar", "Priscila", "Ramiro", "Raquel",
    "Rebeca", "Renzo", "Rocío", "Rodolfo", "Rogelio", "Rolando", "Rosalyn", "Roxana",
    "Ruth", "Samuel", "Santiago", "Saúl", "Silvia", "Susana", "Tatiana", "Teresa",
    "Tomás", "Úrsula", "Verónica", "Vicente", "Violeta", "Wilfredo", "Yanet", "Yesenia",
]

APELLIDOS_P = [
    "Acosta", "Aguilar", "Alarcón", "Alvarado", "Álvarez", "Apaza", "Arias", "Atencio",
    "Ávila", "Ayala", "Barrios", "Bautista", "Benavides", "Berrocal", "Bustamante", "Cabrera",
    "Cáceres", "Calderón", "Campos", "Cárdenas", "Carrasco", "Carrillo", "Castillo", "Castro",
    "Ccahuana", "Cervantes", "Chávez", "Choque", "Coaquira", "Colque", "Condori", "Córdova",
    "Cornejo", "Cruz", "Cruzado", "Cueva", "Delgado", "Díaz", "Domínguez", "Escobar",
    "Espinoza", "Estrada", "Farfán", "Fernández", "Flores", "Fuentes", "Gallegos", "Gamarra",
    "García", "Gómez", "Gonzales", "Guerrero", "Gutiérrez", "Guzmán", "Herrera", "Huamán",
    "Huanca", "Huaracha", "Ibáñez", "Jiménez", "Juárez", "Linares", "Llerena", "López",
    "Lozano", "Luna", "Maldonado", "Mamani", "Manrique", "Martínez", "Medina", "Mejía",
    "Méndez", "Mendoza", "Miranda", "Molina", "Montes", "Morales", "Moreno", "Muñoz",
    "Muriel", "Navarro", "Nina", "Núñez", "Ochoa", "Ojeda", "Olivares", "Ortega",
    "Ortiz", "Pacheco", "Palacios", "Palomino", "Paredes", "Paucar", "Peña", "Peralta",
    "Pérez", "Pinto", "Ponce", "Portugal", "Quispe", "Ramírez", "Ramos", "Reyes",
    "Ríos", "Rivera", "Robles", "Rodríguez", "Rojas", "Romero", "Rosales", "Ruiz",
    "Salas", "Salazar", "Sánchez", "Sandoval", "Santamaría", "Silva", "Solís", "Sosa",
    "Soto", "Suárez", "Tapia", "Tejada", "Ticona", "Torres", "Trujillo", "Valdez",
    "Valdivia", "Valencia", "Vargas", "Vásquez", "Vega", "Velásquez", "Vera", "Vidal",
    "Vilca", "Villanueva", "Yáñez", "Zambrano", "Zavala", "Zeballos", "Zúñiga",
]

DOCENTES_BASE = [
    ("DOC-101", "Ricardo", "Paredes Soto"),
    ("DOC-102", "Carlos", "Atencio Torres"),
    ("DOC-103", "Sayely", "Alarcón Cárdenas"),
    ("DOC-104", "Mariella", "Muriel Cruzado"),
    ("DOC-105", "Cesar", "Palomino Berrocal"),
]

ESTUDIANTES_BASE_SISTEMAS = [
    ("U23231304", "Sayely Rosalyn", "Alarcón Cárdenas"),
    ("U23261984", "Mariella Nancy", "Muriel Cruzado"),
    ("U23235344", "Cesar Edu", "Palomino Berrocal"),
]


def enmascarar_credenciales(url: str) -> str:
    if not url:
        return ""
    return re.sub(r"(://[^:/@]+:)[^@]+(@)", r"\1********\2", url)


def _cargar_env_local() -> None:
    for fname in (".env", ".env.local"):
        for carpeta in (Path.cwd(), *Path(__file__).resolve().parents):
            archivo = carpeta / fname
            if archivo.is_file():
                for linea in archivo.read_text(encoding="utf-8").splitlines():
                    linea = linea.strip()
                    if linea and not linea.startswith("#") and "=" in linea:
                        clave, valor = linea.split("=", 1)
                        os.environ.setdefault(clave.strip(), valor.strip())
                break


def localizar_excel() -> Path:
    env_path = os.environ.get("EXCEL_DATA_PATH")
    candidatos = [
        Path(env_path) if env_path else None,
        BASE_DIR / "data (25).xlsx",
        BASE_DIR.parent / "data (25).xlsx",
        Path(r"c:\Users\edupa\Downloads\data (25).xlsx"),
    ]
    for p in candidatos:
        if p and p.is_file():
            return p
    raise SystemExit("No se encontró el archivo 'data (25).xlsx'. Define EXCEL_DATA_PATH o colócalo en Downloads.")


def limpiar_texto(val) -> str | None:
    if val is None:
        return None
    s = str(val).strip()
    return s if s != "" else None


def limpiar_entero(val) -> int:
    if val is None or str(val).strip() == "":
        return 0
    return int(round(float(val)))


def limpiar_decimal(val) -> str | None:
    if val is None or str(val).strip() == "":
        return None
    num = float(val)
    return str(int(num)) if num.is_integer() else str(num)


def limpiar_hora(val) -> str:
    s = limpiar_texto(val) or "07:00"
    if len(s) == 5 and ":" in s:
        return f"{s}:00"
    if len(s) >= 8 and ":" in s:
        return s[:8]
    return s


def hora_a_min(hhmmss: str) -> int:
    parts = hhmmss.split(":")
    return int(parts[0]) * 60 + int(parts[1])


def limpiar_clase(val) -> str | None:
    s = limpiar_texto(val)
    if not s:
        return None
    return s[2:] if len(s) > 2 else s


def es_aula_virtual(clase: str | None) -> bool:
    if not clase:
        return False
    u = clase.strip().upper()
    return u.startswith("AV") or u == "A0000" or u.startswith("TV")


def slug_carrera(carrera: str) -> str:
    s = unicodedata.normalize("NFKD", carrera).encode("ascii", "ignore").decode("ascii").lower()
    s = re.sub(r"[^a-z0-9]+", ".", s).strip(".")
    return s[:40]


class GeneradorNombresUnicos:
    """Garantiza 100% de unicidad global de nombre_completo en toda la universidad."""

    def __init__(self) -> None:
        self.usados: set[str] = set()
        self._cursor = 0
        self._n1 = len(PRIMEROS_NOMBRES)
        self._n2 = len(SEGUNDOS_NOMBRES)
        self._a1 = len(APELLIDOS_P)

    def registrar(self, nombre_completo: str) -> None:
        self.usados.add(nombre_completo.strip().upper())

    def siguiente(self) -> tuple[str, str, str]:
        while True:
            idx = self._cursor
            self._cursor += 1
            # Permutación determinista libre de colisiones
            i1 = (idx * 7 + 3) % self._n1
            i2 = ((idx // self._n1) * 13 + 5) % self._n2
            ia1 = ((idx // (self._n1 * self._n2)) * 17 + (idx % self._a1)) % self._a1
            ia2 = ((idx // (self._n1 * self._n2)) * 29 + (idx // 3) + 11) % self._a1
            if ia1 == ia2:
                ia2 = (ia2 + 1) % self._a1
            n1 = PRIMEROS_NOMBRES[i1]
            n2 = SEGUNDOS_NOMBRES[i2]
            if n1 == n2:
                n2 = SEGUNDOS_NOMBRES[(i2 + 1) % self._n2]
            nombres = f"{n1} {n2}"
            apellidos = f"{APELLIDOS_P[ia1]} {APELLIDOS_P[ia2]}"
            completo = f"{nombres} {apellidos}"
            clave = completo.upper()
            if clave not in self.usados:
                self.usados.add(clave)
                return nombres, apellidos, completo


def bloques_se_solapan(bloques_a: list[tuple[str, int, int]], bloques_b: list[tuple[str, int, int]]) -> bool:
    for d1, i1, f1 in bloques_a:
        for d2, i2, f2 in bloques_b:
            if d1 == d2 and i1 < f2 and i2 < f1:
                return True
    return False


def leer_excel_crudo(excel_path: Path) -> list[dict]:
    print(f"1. Leyendo Excel '{excel_path.name}' (hoja 'Export')...")
    wb = openpyxl.load_workbook(excel_path, read_only=True, data_only=True)
    ws = wb["Export"]
    rows_iter = ws.iter_rows(values_only=True)
    headers = [str(h).strip() if h is not None else "" for h in next(rows_iter)]
    idx = {h: i for i, h in enumerate(headers)}

    registros: list[dict] = []
    descartadas = 0
    for row in rows_iter:
        cod_curso = limpiar_texto(row[idx["COD_CURSO"]])
        curso = limpiar_texto(row[idx["CURSO"]])
        if not cod_curso or not curso:
            descartadas += 1
            continue
        clase_limpia = limpiar_clase(row[idx["CLASE"]])
        es_virtual = es_aula_virtual(clase_limpia)
        modalidad_raw = limpiar_texto(row[idx["MODALIDAD"]]) or "PRESENCIAL"
        if es_virtual and "SEMI" not in modalidad_raw.upper():
            modalidad_raw = "REMOTO"
        tipo_clase = limpiar_texto(row[idx["TIPO_CLASE"]])
        if es_virtual and not tipo_clase:
            tipo_clase = "Clase Virtual"
        tipo_norm = (tipo_clase or "").upper()
        tipo_salon = "PRACTICA" if ("PRACT" in tipo_norm or "PRÁCT" in tipo_norm or "LAB" in tipo_norm) else "TEORIA"
        hi = limpiar_hora(row[idx["HORA INICIO"]])
        hf = limpiar_hora(row[idx["HORA FIN"]])
        registros.append({
            "cod_curso": cod_curso,
            "curso": curso,
            "catalogo": limpiar_texto(row[idx["CATALOGO"]]),
            "ciclo": limpiar_texto(row[idx["CICLO"]]),
            "seccion": limpiar_texto(row[idx["SECCION"]]) or "0001",
            "carrera": limpiar_texto(row[idx["CARRERA"]]) or "GENERAL",
            "modalidad": modalidad_raw,
            "tipo_clase": tipo_clase,
            "tipo_salon": tipo_salon,
            "aforo": limpiar_entero(row[idx["AFORO"]]),
            "inscritos": limpiar_entero(row[idx["INSCRITOS"]]),
            "grado": limpiar_texto(row[idx["GRADO"]]),
            "dia_clase": limpiar_texto(row[idx["DIA_CLASE"]]) or "Lunes",
            "hora_inicio": hi,
            "hora_fin": hf,
            "hi_min": hora_a_min(hi),
            "hf_min": hora_a_min(hf),
            "horas_prog": limpiar_decimal(row[idx["HORAS_PROG"]]),
            "clase": clase_limpia,
            "es_aula_virtual": es_virtual,
            "tiempo_traslado_min": 15,
        })
    wb.close()
    print(f"   Registros válidos: {len(registros)} (descartadas: {descartadas})")
    return registros


def construir_modelo_completo(registros: list[dict]):
    gen_nombres = GeneradorNombresUnicos()

    # Reservar nombres base de docentes y estudiantes primero para unicidad global
    for _, n, a in DOCENTES_BASE:
        gen_nombres.registrar(f"{n} {a}")
    for _, n, a in ESTUDIANTES_BASE_SISTEMAS:
        gen_nombres.registrar(f"{n} {a}")

    # REGLA 1: 1 Coordinador por cada una de las 31 carreras
    carreras = sorted({r["carrera"] for r in registros})
    coordinadores: list[dict] = []
    coord_por_carrera: dict[str, dict] = {}
    correos_usados: set[str] = set()

    for i, carrera in enumerate(carreras, start=1):
        cod = f"COORD-{i:02d}"
        _, _, nombre_completo = gen_nombres.siguiente()
        base_slug = slug_carrera(carrera)
        correo = f"coord.{base_slug}@utp.edu.pe"
        if correo in correos_usados:
            correo = f"coord.{base_slug}.{i}@utp.edu.pe"
        correos_usados.add(correo)
        c = {
            "codigo": cod,
            "nombre_completo": nombre_completo,
            "correo": correo,
            "carrera": carrera,
        }
        coordinadores.append(c)
        coord_por_carrera[carrera] = c

    print(f"2. REGLA 1: Generados {len(coordinadores)} coordinadores únicos (1 por carrera).")

    # Agrupar sesiones por sección (COD_CURSO, SECCION) y calcular horas semanales por sección
    secciones_bloques: dict[tuple[str, str], list[tuple[str, int, int]]] = defaultdict(list)
    secciones_horas: dict[tuple[str, str], float] = defaultdict(float)
    secciones_meta: dict[tuple[str, str], dict] = {}
    for r in registros:
        key = (r["cod_curso"], r["seccion"])
        secciones_bloques[key].append((r["dia_clase"], r["hi_min"], r["hf_min"]))
        hp_val = float(r["horas_prog"]) if r["horas_prog"] else round((r["hf_min"] - r["hi_min"]) / 45.0, 1)
        secciones_horas[key] += hp_val
        if key not in secciones_meta:
            secciones_meta[key] = {
                "cod_curso": r["cod_curso"],
                "curso": r["curso"],
                "seccion": r["seccion"],
                "carrera": r["carrera"],
                "inscritos": r["inscritos"],
            }

    # Descontar horas base de horarios.csv (DOC-101..DOC-105) para no exceder 36h/26h combinados
    horas_legacy_doc: dict[str, float] = defaultdict(float)
    legacy_horarios_csv = DATA_DIR / "horarios.csv"
    if legacy_horarios_csv.is_file():
        with legacy_horarios_csv.open("r", encoding="utf-8", newline="") as f_leg:
            for row_leg in csv.DictReader(f_leg):
                dcod = (row_leg.get("docente_codigo") or "").strip().upper()
                hi_s = row_leg.get("hora_inicio") or "07:00"
                hf_s = row_leg.get("hora_fin") or "08:30"
                if dcod:
                    horas_legacy_doc[dcod] += round((hora_a_min(hf_s) - hora_a_min(hi_s)) / 45.0, 1)

    # REGLA 2: Docentes sin cruces en horarios regulares Y respetando topes contractuales:
    # - TIEMPO_COMPLETO: rango 33–38 hrs (tope regular 36 hrs para dejar margen a recuperaciones)
    # - TIEMPO_PARCIAL: rango 0–28 hrs (tope regular 26 hrs para dejar margen a recuperaciones)
    docentes: list[dict] = []
    docentes_bloques: dict[str, list[tuple[str, int, int]]] = {}
    docentes_horas: dict[str, float] = {}
    docentes_tope: dict[str, float] = {}

    def crear_docente(cod: str, n: str, a: str, full: str, es_tc: bool) -> dict:
        d_obj = {
            "codigo": cod,
            "nombres": n,
            "apellidos": a,
            "nombre_completo": full,
            "tipo_contrato": "TIEMPO_COMPLETO" if es_tc else "TIEMPO_PARCIAL",
        }
        docentes.append(d_obj)
        docentes_bloques[cod] = []
        docentes_horas[cod] = horas_legacy_doc.get(cod, 0.0)
        docentes_tope[cod] = 36.0 if es_tc else 26.0
        return d_obj

    for idx_b, (cod, n, a) in enumerate(DOCENTES_BASE):
        crear_docente(cod, n, a, f"{n} {a}", es_tc=(idx_b % 2 == 0))

    next_doc_num = 106
    seccion_docente: dict[tuple[str, str], dict] = {}

    # Empaquetado First-Fit Decreasing por horas de sección:
    # Primero llena docentes Tiempo Completo (33..36h) y luego Tiempo Parcial (<=26h)
    secciones_ordenadas = sorted(secciones_bloques.keys(), key=lambda k: (-secciones_horas[k], -len(secciones_bloques[k]), k))
    for key in secciones_ordenadas:
        bloques = secciones_bloques[key]
        hrs_sec = secciones_horas[key]
        asignado = None

        # Priorizar docentes TC que aún no llegan a 33h, luego cualquier docente con cupo <= tope
        for d in docentes:
            cod = d["codigo"]
            if docentes_horas[cod] + hrs_sec <= docentes_tope[cod]:
                if not bloques_se_solapan(docentes_bloques[cod], bloques):
                    asignado = d
                    break

        if asignado is None:
            cod = f"DOC-{next_doc_num}"
            next_doc_num += 1
            n, a, full = gen_nombres.siguiente()
            # Alternar 60% Tiempo Completo (36h) y 40% Tiempo Parcial (26h)
            es_tc = (len(docentes) % 5) < 3
            asignado = crear_docente(cod, n, a, full, es_tc=es_tc)

        docentes_bloques[asignado["codigo"]].extend(bloques)
        docentes_horas[asignado["codigo"]] += hrs_sec
        seccion_docente[key] = asignado

    # Clasificación final coherente:
    # - Si un docente quedó <= 28h -> TIEMPO_PARCIAL
    # - Si quedó 33..38h -> TIEMPO_COMPLETO
    # - Si alguno quedó en el hueco 29..32h -> mover 1 sección suya a un nuevo docente TIEMPO_PARCIAL para dejarlo <=28h
    secciones_por_doc: dict[str, list[tuple[str, str]]] = defaultdict(list)
    for k, d in seccion_docente.items():
        secciones_por_doc[d["codigo"]].append(k)

    for d in list(docentes):
        cod = d["codigo"]
        while 28.0 < docentes_horas[cod] < 33.0 and secciones_por_doc[cod]:
            sec_mover = min(secciones_por_doc[cod], key=lambda k: secciones_horas[k])
            secciones_por_doc[cod].remove(sec_mover)
            docentes_horas[cod] -= secciones_horas[sec_mover]
            # Buscar docente TP con espacio <= 26h o crear uno nuevo
            destino = None
            for cand in docentes:
                ccod = cand["codigo"]
                if ccod != cod and docentes_horas[ccod] + secciones_horas[sec_mover] <= 26.0:
                    if not bloques_se_solapan(docentes_bloques[ccod], secciones_bloques[sec_mover]):
                        destino = cand
                        break
            if destino is None:
                ncod = f"DOC-{next_doc_num}"
                next_doc_num += 1
                n, a, full = gen_nombres.siguiente()
                destino = crear_docente(ncod, n, a, full, es_tc=False)
            docentes_bloques[destino["codigo"]].extend(secciones_bloques[sec_mover])
            docentes_horas[destino["codigo"]] += secciones_horas[sec_mover]
            seccion_docente[sec_mover] = destino
            secciones_por_doc[destino["codigo"]].append(sec_mover)

    for d in docentes:
        h_tot = docentes_horas[d["codigo"]]
        d["tipo_contrato"] = "TIEMPO_COMPLETO" if h_tot >= 33.0 else "TIEMPO_PARCIAL"

    # Aplicar coordinador y docente asignado a las 10,227 filas
    for r in registros:
        c = coord_por_carrera[r["carrera"]]
        d = seccion_docente[(r["cod_curso"], r["seccion"])]
        r["coordinador_codigo"] = c["codigo"]
        r["coordinador_curso"] = f"{c['codigo']} — {c['nombre_completo']}"
        r["cod_docente"] = d["codigo"]
        r["nom_docente"] = d["nombre_completo"]

    tc_cnt = sum(1 for d in docentes if d["tipo_contrato"] == "TIEMPO_COMPLETO")
    tp_cnt = sum(1 for d in docentes if d["tipo_contrato"] == "TIEMPO_PARCIAL")
    excedidos = sum(1 for d in docentes if (d["tipo_contrato"] == "TIEMPO_COMPLETO" and (docentes_horas[d["codigo"]] > 38 or docentes_horas[d["codigo"]] < 33)) or (d["tipo_contrato"] == "TIEMPO_PARCIAL" and docentes_horas[d["codigo"]] > 28))
    print(f"3. REGLA 2: Asignados {len(docentes)} docentes ({tc_cnt} TC 33-38h, {tp_cnt} TP <=28h, {excedidos} fuera de rango) a {len(secciones_meta)} secciones con 0 cruces regulares.")

    # REGLA 3: Estudiantes 100% únicos y matrícula exacta según INSCRITOS por (COD_CURSO, SECCION)
    estudiantes: list[dict] = []
    estudiantes_por_carrera: dict[str, list[dict]] = defaultdict(list)
    est_cursos: dict[str, set[str]] = {}
    est_bloques: dict[str, list[tuple[str, int, int]]] = {}

    carrera_sistemas = "ING. DE SISTEMAS E INFORMÁTICA"
    for cod, n, a in ESTUDIANTES_BASE_SISTEMAS:
        full = f"{n} {a}"
        e = {"codigo": cod, "nombres": n, "apellidos": a, "nombre_completo": full, "carrera": carrera_sistemas}
        estudiantes.append(e)
        estudiantes_por_carrera[carrera_sistemas].append(e)
        est_cursos[cod] = set()
        est_bloques[cod] = []

    est_seq = 1

    def crear_estudiante(carrera: str) -> dict:
        nonlocal est_seq
        cod = f"U25{est_seq:06d}"
        est_seq += 1
        n, a, full = gen_nombres.siguiente()
        e = {"codigo": cod, "nombres": n, "apellidos": a, "nombre_completo": full, "carrera": carrera}
        estudiantes.append(e)
        estudiantes_por_carrera[carrera].append(e)
        est_cursos[cod] = set()
        est_bloques[cod] = []
        return e

    matriculas: list[dict] = []
    MAX_CURSOS_POR_EST = 5

    # Procesar por carrera para reutilización rápida sin cruces ni repetición de COD_CURSO
    secciones_por_carrera: dict[str, list[tuple[str, str]]] = defaultdict(list)
    for key, meta in secciones_meta.items():
        secciones_por_carrera[meta["carrera"]].append(key)

    for carrera in carreras:
        pool = estudiantes_por_carrera[carrera]
        cursor_pool = 0
        for key in sorted(secciones_por_carrera[carrera]):
            meta = secciones_meta[key]
            requeridos = meta["inscritos"]
            if requeridos <= 0:
                continue
            cod_curso = meta["cod_curso"]
            curso = meta["curso"]
            seccion = meta["seccion"]
            bloques = secciones_bloques[key]

            elegidos: list[dict] = []
            pool_len = len(pool)
            if pool_len > 0:
                revisados = 0
                idx_p = cursor_pool % pool_len
                while len(elegidos) < requeridos and revisados < pool_len:
                    cand = pool[idx_p]
                    cod_e = cand["codigo"]
                    cursos_e = est_cursos[cod_e]
                    if len(cursos_e) < MAX_CURSOS_POR_EST and cod_curso not in cursos_e:
                        if not bloques_se_solapan(est_bloques[cod_e], bloques):
                            elegidos.append(cand)
                    idx_p = (idx_p + 1) % pool_len
                    revisados += 1
                cursor_pool = idx_p

            while len(elegidos) < requeridos:
                nuevo = crear_estudiante(carrera)
                elegidos.append(nuevo)

            for est in elegidos:
                cod_e = est["codigo"]
                est_cursos[cod_e].add(cod_curso)
                est_bloques[cod_e].extend(bloques)
                matriculas.append({
                    "estudiante_codigo": cod_e,
                    "estudiante_nombre_completo": est["nombre_completo"],
                    "cod_curso": cod_curso,
                    "curso": curso,
                    "seccion": seccion,
                    "carrera": carrera,
                })

    # Verificaciones en memoria antes de escribir CSV o Neon
    assert len({c["carrera"] for c in coordinadores}) == len(coordinadores) == 31
    assert len({e["nombre_completo"].upper() for e in estudiantes}) == len(estudiantes)
    assert len({(m["estudiante_codigo"], m["cod_curso"]) for m in matriculas}) == len(matriculas)

    print(
        f"4. REGLA 3: Generados {len(estudiantes)} estudiantes 100% únicos y "
        f"{len(matriculas)} matrículas exactas (0 duplicados estudiante/curso)."
    )
    return coordinadores, docentes, estudiantes, registros, matriculas


def exportar_csvs(coordinadores, docentes, estudiantes, registros, matriculas) -> None:
    DATA_DIR.mkdir(parents=True, exist_ok=True)

    with (DATA_DIR / "coordinadores.csv").open("w", encoding="utf-8", newline="\n") as f:
        w = csv.writer(f, delimiter=";", lineterminator="\n")
        w.writerow(["codigo", "nombre_completo", "correo", "carrera"])
        for c in coordinadores:
            w.writerow([c["codigo"], c["nombre_completo"], c["correo"], c["carrera"]])

    with (DATA_DIR / "docentes.csv").open("w", encoding="utf-8", newline="\n") as f:
        w = csv.writer(f, delimiter=";", lineterminator="\n")
        w.writerow(["codigo", "nombres", "apellidos", "nombre_completo"])
        for d in docentes:
            w.writerow([d["codigo"], d["nombres"], d["apellidos"], d["nombre_completo"]])

    with (DATA_DIR / "horarios_presenciales.csv").open("w", encoding="utf-8", newline="\n") as f:
        w = csv.writer(f, delimiter=";", lineterminator="\n")
        w.writerow(["COORDINADOR_CODIGO"] + COLUMNAS_CONSERVADAS)
        for r in registros:
            w.writerow([
                r["coordinador_codigo"],
                r["coordinador_curso"],
                r["cod_docente"],
                r["nom_docente"],
                r["cod_curso"],
                r["curso"],
                r["catalogo"] or "",
                r["ciclo"] or "",
                r["seccion"] or "",
                r["carrera"] or "",
                r["modalidad"] or "",
                r["tipo_clase"] or "",
                r["aforo"],
                r["inscritos"],
                r["grado"] or "",
                r["dia_clase"] or "",
                r["hora_inicio"] or "",
                r["hora_fin"] or "",
                r["horas_prog"] or "",
                r["clase"] or "",
            ])

    with (DATA_DIR / "estudiantes_presenciales.csv").open("w", encoding="utf-8", newline="\n") as f:
        w = csv.writer(f, delimiter=";", lineterminator="\n")
        w.writerow(["codigo", "nombres", "apellidos", "nombre_completo", "carrera"])
        for e in estudiantes:
            w.writerow([e["codigo"], e["nombres"], e["apellidos"], e["nombre_completo"], e["carrera"]])

    with (DATA_DIR / "matriculas_presenciales.csv").open("w", encoding="utf-8", newline="\n") as f:
        w = csv.writer(f, delimiter=";", lineterminator="\n")
        w.writerow(["estudiante_codigo", "estudiante_nombre_completo", "cod_curso", "curso", "seccion", "carrera"])
        for m in matriculas:
            w.writerow([
                m["estudiante_codigo"],
                m["estudiante_nombre_completo"],
                m["cod_curso"],
                m["curso"],
                m["seccion"],
                m["carrera"],
            ])

    print("5. CSVs de respaldo H2 exportados correctamente en src/main/resources/data/.")


def neon_sql_http(http_url: str, conn_str: str, query: str, params: list | None = None) -> dict:
    payload = json.dumps({"query": query, "params": params or []}).encode("utf-8")
    req = urllib.request.Request(
        http_url,
        data=payload,
        headers={
            "Content-Type": "application/json; charset=UTF-8",
            "Neon-Connection-String": conn_str,
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=90) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as err:
        body = err.read().decode("utf-8", errors="replace")
        body = re.sub(r"npg_[A-Za-z0-9]+", "********", body)
        raise SystemExit(f"Neon HTTP {err.code}: {body}")


def insertar_lotes(http_url: str, conn_str: str, tabla: str, cols: list[str], rows: list[list], batch_size: int) -> None:
    ncols = len(cols)
    cols_sql = ", ".join(cols)
    total = len(rows)
    for start in range(0, total, batch_size):
        chunk = rows[start : start + batch_size]
        placeholders = []
        params = []
        idx_p = 1
        for r in chunk:
            ph = ", ".join(f"${idx_p + i}" for i in range(ncols))
            placeholders.append(f"({ph})")
            params.extend(r)
            idx_p += ncols
        sql = f"INSERT INTO {tabla} ({cols_sql}) VALUES {', '.join(placeholders)};"
        neon_sql_http(http_url, conn_str, sql, params)
        if (start // batch_size) % 20 == 0 or start + batch_size >= total:
            print(f"   [{tabla}] {min(start + batch_size, total)}/{total}...")


def subir_a_neon(coordinadores, docentes, estudiantes, registros, matriculas, http_url: str, conn_str: str) -> None:
    print(f"6. Subiendo modelo completo a Neon PostgreSQL ({enmascarar_credenciales(conn_str)})...")

    neon_sql_http(http_url, conn_str, "DROP TABLE IF EXISTS coordinadores, horarios_presenciales, matriculas, estudiantes, docentes CASCADE;")

    neon_sql_http(http_url, conn_str, """
        CREATE TABLE coordinadores (
            id SERIAL PRIMARY KEY,
            codigo VARCHAR(30) UNIQUE NOT NULL,
            nombre_completo VARCHAR(180) UNIQUE NOT NULL,
            correo VARCHAR(150) UNIQUE NOT NULL,
            carrera VARCHAR(150) UNIQUE NOT NULL
        );
    """)
    neon_sql_http(http_url, conn_str, """
        CREATE TABLE docentes (
            id SERIAL PRIMARY KEY,
            codigo VARCHAR(50) UNIQUE NOT NULL,
            nombres VARCHAR(150),
            apellidos VARCHAR(150),
            nombre_completo VARCHAR(220) UNIQUE NOT NULL
        );
    """)
    neon_sql_http(http_url, conn_str, """
        CREATE TABLE estudiantes (
            id SERIAL PRIMARY KEY,
            codigo VARCHAR(50) UNIQUE NOT NULL,
            nombres VARCHAR(150),
            apellidos VARCHAR(150),
            nombre_completo VARCHAR(220) UNIQUE NOT NULL,
            carrera VARCHAR(150)
        );
    """)
    neon_sql_http(http_url, conn_str, """
        CREATE TABLE horarios_presenciales (
            id SERIAL PRIMARY KEY,
            coordinador_codigo VARCHAR(30),
            coordinador_curso VARCHAR(150),
            cod_docente VARCHAR(30),
            nom_docente VARCHAR(150),
            cod_curso VARCHAR(30) NOT NULL,
            curso VARCHAR(200) NOT NULL,
            catalogo VARCHAR(50),
            ciclo VARCHAR(20),
            seccion VARCHAR(30),
            carrera VARCHAR(150),
            modalidad VARCHAR(40),
            tipo_clase VARCHAR(80),
            tipo_salon VARCHAR(20),
            aforo INTEGER,
            inscritos INTEGER,
            grado VARCHAR(30),
            dia_clase VARCHAR(30),
            hora_inicio TIME,
            hora_fin TIME,
            horas_prog NUMERIC(6, 2),
            clase VARCHAR(50),
            tiempo_traslado_min INTEGER DEFAULT 15
        );
    """)
    neon_sql_http(http_url, conn_str, """
        CREATE TABLE matriculas (
            id SERIAL PRIMARY KEY,
            estudiante_codigo VARCHAR(50) NOT NULL,
            estudiante_nombre_completo VARCHAR(220),
            cod_curso VARCHAR(150) NOT NULL,
            curso VARCHAR(200) NOT NULL,
            seccion VARCHAR(30),
            carrera VARCHAR(150),
            CONSTRAINT uk_matricula_est_codcurso UNIQUE (estudiante_codigo, cod_curso)
        );
    """)

    insertar_lotes(
        http_url, conn_str, "coordinadores",
        ["codigo", "nombre_completo", "correo", "carrera"],
        [[c["codigo"], c["nombre_completo"], c["correo"], c["carrera"]] for c in coordinadores],
        batch_size=50,
    )
    insertar_lotes(
        http_url, conn_str, "docentes",
        ["codigo", "nombres", "apellidos", "nombre_completo"],
        [[d["codigo"], d["nombres"], d["apellidos"], d["nombre_completo"]] for d in docentes],
        batch_size=250,
    )
    insertar_lotes(
        http_url, conn_str, "estudiantes",
        ["codigo", "nombres", "apellidos", "nombre_completo", "carrera"],
        [[e["codigo"], e["nombres"], e["apellidos"], e["nombre_completo"], e["carrera"]] for e in estudiantes],
        batch_size=1000,
    )
    insertar_lotes(
        http_url, conn_str, "horarios_presenciales",
        [
            "coordinador_codigo", "coordinador_curso", "cod_docente", "nom_docente",
            "cod_curso", "curso", "catalogo", "ciclo", "seccion", "carrera",
            "modalidad", "tipo_clase", "tipo_salon", "aforo", "inscritos", "grado",
            "dia_clase", "hora_inicio", "hora_fin", "horas_prog", "clase", "tiempo_traslado_min",
        ],
        [
            [
                r["coordinador_codigo"], r["coordinador_curso"], r["cod_docente"], r["nom_docente"],
                r["cod_curso"], r["curso"], r["catalogo"], r["ciclo"], r["seccion"], r["carrera"],
                r["modalidad"], r["tipo_clase"], r["tipo_salon"], r["aforo"], r["inscritos"], r["grado"],
                r["dia_clase"], r["hora_inicio"], r["hora_fin"], r["horas_prog"], r["clase"], r["tiempo_traslado_min"],
            ]
            for r in registros
        ],
        batch_size=300,
    )
    insertar_lotes(
        http_url, conn_str, "matriculas",
        ["estudiante_codigo", "estudiante_nombre_completo", "cod_curso", "curso", "seccion", "carrera"],
        [
            [
                m["estudiante_codigo"], m["estudiante_nombre_completo"],
                m["cod_curso"], m["curso"], m["seccion"], m["carrera"],
            ]
            for m in matriculas
        ],
        batch_size=1500,
    )

    neon_sql_http(http_url, conn_str, "CREATE INDEX idx_hp_clase_dia ON horarios_presenciales (clase, dia_clase);")
    neon_sql_http(http_url, conn_str, "CREATE INDEX idx_hp_carrera ON horarios_presenciales (carrera);")
    neon_sql_http(http_url, conn_str, "CREATE INDEX idx_mat_curso_sec ON matriculas (cod_curso, seccion);")

    # 7. Verificación de las 4 invariantes SQL en Neon PostgreSQL
    verif = neon_sql_http(http_url, conn_str, """
        SELECT
            (SELECT COUNT(*)::int FROM coordinadores) AS coord_total,
            (SELECT COUNT(DISTINCT carrera)::int FROM coordinadores) AS coord_carreras,
            (SELECT COUNT(*)::int FROM docentes) AS docentes_total,
            (SELECT COUNT(*)::int FROM estudiantes) AS est_total,
            (SELECT COUNT(DISTINCT nombre_completo)::int FROM estudiantes) AS est_nombres_unicos,
            (SELECT COUNT(*)::int FROM horarios_presenciales) AS horarios_presenciales_total,
            (SELECT COUNT(*)::int FROM matriculas) AS matriculas_total,
            (SELECT COUNT(*)::int FROM (
                SELECT estudiante_codigo, cod_curso
                FROM matriculas
                GROUP BY estudiante_codigo, cod_curso
                HAVING COUNT(*) > 1
            ) dup) AS duplicados_matricula,
            (SELECT COUNT(*)::int FROM horarios_presenciales a
             JOIN horarios_presenciales b
               ON a.id < b.id
              AND a.cod_docente = b.cod_docente
              AND a.dia_clase = b.dia_clase
              AND (a.cod_curso <> b.cod_curso OR a.seccion <> b.seccion)
              AND a.hora_inicio < b.hora_fin
              AND b.hora_inicio < a.hora_fin
            ) AS cruces_docente_regular;
    """)
    print("7. AUDITORÍA SQL EN NEON POSTGRESQL:", verif.get("rows"))


def main() -> None:
    _cargar_env_local()
    excel_path = localizar_excel()
    registros = leer_excel_crudo(excel_path)
    coordinadores, docentes, estudiantes, registros, matriculas = construir_modelo_completo(registros)
    exportar_csvs(coordinadores, docentes, estudiantes, registros, matriculas)

    http_url = os.environ.get("NEON_HTTP_URL")
    conn_str = os.environ.get("NEON_CONNECTION_STRING")
    if http_url and conn_str and "********" not in conn_str and "***" not in conn_str:
        subir_a_neon(coordinadores, docentes, estudiantes, registros, matriculas, http_url, conn_str)
    else:
        print("Aviso: NEON_HTTP_URL o NEON_CONNECTION_STRING no definidos; solo se generaron los CSVs H2.")


if __name__ == "__main__":
    main()
