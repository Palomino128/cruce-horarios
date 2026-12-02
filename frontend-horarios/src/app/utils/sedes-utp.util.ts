export type ClaveSede = 'TODAS' | 'TACNA_ARICA' | 'PARRA_1' | 'PARRA_2' | 'VIRTUAL';

export interface InfoSede {
  clave: Exclude<ClaveSede, 'TODAS' | 'VIRTUAL'>;
  nombre: string;
  pabellones: string;
  subterraneaDetalle: string;
  maxSotano: number;
}

export interface InfoAula {
  codigo: string;
  pabellon: string;
  sede: string;
  claveSede: Exclude<ClaveSede, 'TODAS'> | null;
  pisoEtiqueta: string;
  pisoOrden: number;
  esSubterranea: boolean;
  esVirtual: boolean;
  valida: boolean;
}

export const SEDES_UTP: InfoSede[] = [
  {
    clave: 'TACNA_ARICA',
    nombre: 'Sede Tacna y Arica',
    pabellones: 'A – B',
    subterraneaDetalle: 'Sótano -1 (ej. AS101, BS102)',
    maxSotano: 1
  },
  {
    clave: 'PARRA_1',
    nombre: 'Sede Parra 1',
    pabellones: 'C – G',
    subterraneaDetalle: 'Sótano -1 y -2 (ej. CS101, DS201, GS0102)',
    maxSotano: 2
  },
  {
    clave: 'PARRA_2',
    nombre: 'Sede Parra 2',
    pabellones: 'H – J',
    subterraneaDetalle: 'Sótano -1 y -2 (ej. HS101, IS202, JS104)',
    maxSotano: 2
  }
];

export const SALONES_PRINCIPALES_UTP: string[] = [
  'A0101', 'A0102', 'A0107', 'A0110', 'A0209', 'A0217',
  'I0303', 'I0304', 'IS103', 'IS208', 'J0202', 'J0406'
];

export const REGEX_AULA_UTP = /^([AB](S1\d{2}|[1-9]\d{2})|[C-G](S[12]\d{2}|[1-9]\d{2})|[H-J](S[12]\d{2}|[1-9]\d{2}))$/i;

const RE_TACNA = /^[AB](S1\d{2}|[1-9]\d{2})$/;
const RE_PARRA_1 = /^[C-G](S[12]\d{2}|[1-9]\d{2})$/;
const RE_PARRA_2 = /^[H-J](S[12]\d{2}|[1-9]\d{2})$/;

export function esAulaVirtual(aula?: string | null): boolean {
  const clean = (aula ?? '').trim().toUpperCase();
  if (!clean) return false;
  return clean.startsWith('AV') || clean === 'A0000' || clean.startsWith('TV')
    || clean === 'REMOTO' || clean === 'VIRTUAL';
}

export function etiquetaEntornoAula(aula?: string | null): string {
  return esAulaVirtual(aula) ? 'Aula Virtual' : 'Aula Física';
}

export function validarAulaUtp(aula?: string | null, obligatorio = false, aulasCatalogo?: Set<string>): string {
  const clean = (aula ?? '').trim().toUpperCase();
  if (!clean) {
    return obligatorio ? 'Ingrese el código del aula (ej. A101, AS101, A0102, GS0104, AV063).' : '';
  }

  if (esAulaVirtual(clean)) {
    return '';
  }

  if (aulasCatalogo && aulasCatalogo.has(clean)) {
    return '';
  }

  const pab = clean[0];
  if (pab === 'A' || pab === 'B') {
    if (RE_TACNA.test(clean)) return '';
    if (/^[AB]S[2-9]\d{2}$/.test(clean)) {
      return `Aula inválida (${clean}): en Sede Tacna y Arica (pabellones A y B) las aulas subterráneas solo llegan al piso -1 (ej. AS101, BS102).`;
    }
    return `Formato inválido (${clean}) para Sede Tacna y Arica: use A/B + piso (ej. A101) o S1xx para sótano -1 (ej. AS101).`;
  }

  if (pab >= 'C' && pab <= 'G') {
    if (RE_PARRA_1.test(clean)) return '';
    if (/^[C-G]S[3-9]\d{2}$/.test(clean)) {
      return `Aula inválida (${clean}): en Sede Parra 1 (pabellones C–G) las aulas subterráneas solo llegan hasta el piso -2 (ej. CS101, DS201).`;
    }
    return `Formato inválido (${clean}) para Sede Parra 1: use C–G + piso (ej. C302) o S1xx/S2xx para sótano -1/-2 (ej. DS201).`;
  }

  if (pab === 'H' || pab === 'I' || pab === 'J') {
    if (RE_PARRA_2.test(clean)) return '';
    if (/^[H-J]S[3-9]\d{2}$/.test(clean)) {
      return `Aula inválida (${clean}): en Sede Parra 2 (pabellones H–J) las aulas subterráneas solo llegan hasta el piso -2 (ej. HS101, IS202, JS104).`;
    }
    return `Formato inválido (${clean}) para Sede Parra 2: use H–J + piso (ej. H203, J0406) o S1xx/S2xx para sótano -1/-2 (ej. HS201, JS104).`;
  }

  return `Pabellón no válido (${clean}). Las 3 sedes UTP son: Sede Tacna y Arica (A–B), Sede Parra 1 (C–G) y Sede Parra 2 (H–J), además de Aulas Virtuales (AV...).`;
}

export function obtenerInfoAula(aula?: string | null): InfoAula {
  const clean = (aula ?? '').trim().toUpperCase();
  if (!clean) {
    return {
      codigo: '',
      pabellon: '',
      sede: 'Por asignar',
      claveSede: null,
      pisoEtiqueta: '',
      pisoOrden: 99,
      esSubterranea: false,
      esVirtual: false,
      valida: false
    };
  }

  if (esAulaVirtual(clean)) {
    return {
      codigo: clean,
      pabellon: 'AV',
      sede: 'Entorno Virtual UTP',
      claveSede: 'VIRTUAL',
      pisoEtiqueta: 'Entorno Virtual',
      pisoOrden: 99,
      esSubterranea: false,
      esVirtual: true,
      valida: true
    };
  }

  if (clean.startsWith('AQP')) {
    return {
      codigo: clean,
      pabellon: 'AQP',
      sede: 'Sede Arequipa',
      claveSede: 'TACNA_ARICA',
      pisoEtiqueta: 'Campus Arequipa',
      pisoOrden: 0,
      esSubterranea: false,
      esVirtual: false,
      valida: true
    };
  }

  const pab = clean[0];
  let sede = 'Sede Parra 2';
  let claveSede: Exclude<ClaveSede, 'TODAS'> = 'PARRA_2';

  if (pab === 'A' || pab === 'B') {
    sede = 'Sede Tacna y Arica';
    claveSede = 'TACNA_ARICA';
  } else if (pab >= 'C' && pab <= 'G') {
    sede = 'Sede Parra 1';
    claveSede = 'PARRA_1';
  } else if (pab === 'H' || pab === 'I' || pab === 'J') {
    sede = 'Sede Parra 2';
    claveSede = 'PARRA_2';
  }

  const esSub = clean.length >= 3 && clean[1] === 'S' && /\d/.test(clean[2]);
  let pisoEtiqueta = '';
  let pisoOrden = 0;

  if (esSub) {
    let pisoNum = clean.length >= 5 && clean[2] === '0' && /\d/.test(clean[3])
      ? Number(clean[3])
      : Number(clean[2]);
    if (pisoNum <= 0) {
      pisoNum = 1;
    }
    pisoEtiqueta = `Sótano -${pisoNum}`;
    pisoOrden = -pisoNum;
  } else if (clean.length >= 5 && clean[1] === '0' && /[1-9]/.test(clean[2])) {
    const pisoNum = Number(clean[2]);
    pisoEtiqueta = `Piso ${pisoNum}`;
    pisoOrden = pisoNum;
  } else if (clean.length >= 2 && /[1-9]/.test(clean[1])) {
    const pisoNum = Number(clean[1]);
    pisoEtiqueta = `Piso ${pisoNum}`;
    pisoOrden = pisoNum;
  }

  return {
    codigo: clean,
    pabellon: pab,
    sede,
    claveSede,
    pisoEtiqueta,
    pisoOrden,
    esSubterranea: esSub,
    esVirtual: false,
    valida: REGEX_AULA_UTP.test(clean)
  };
}

export function ubicacionCortaSinSede(aula?: string | null): string {
  const info = obtenerInfoAula(aula);
  if (!info.codigo) return 'Por asignar';
  if (info.esVirtual) return 'Entorno Virtual';
  const pabTxt = info.pabellon ? `Pab. ${info.pabellon}` : '';
  if (pabTxt && info.pisoEtiqueta) {
    return `${pabTxt} · ${info.pisoEtiqueta}`;
  }
  return pabTxt || info.pisoEtiqueta || 'Aula Física';
}

export function etiquetaUbicacionAula(aula?: string | null): string {
  const info = obtenerInfoAula(aula);
  if (!info.codigo) return 'Por asignar';
  if (info.esVirtual) return 'Aula Virtual UTP · Entorno Virtual';
  return info.pisoEtiqueta ? `${info.sede} · Pab. ${info.pabellon} · ${info.pisoEtiqueta}` : `${info.sede} · Pab. ${info.pabellon}`;
}

export function etiquetaCortaAula(aula?: string | null): string {
  const info = obtenerInfoAula(aula);
  if (!info.codigo) return 'Por asignar';
  if (info.esVirtual) return 'Aula Virtual UTP';
  const sedeCorta =
    info.claveSede === 'TACNA_ARICA' ? 'Tacna y Arica'
      : info.claveSede === 'PARRA_1' ? 'Parra 1'
        : 'Parra 2';
  return info.pisoEtiqueta ? `${sedeCorta} · ${info.pisoEtiqueta}` : sedeCorta;
}

export function perteneceASede(aula: string | null | undefined, sede: ClaveSede): boolean {
  if (sede === 'TODAS') {
    return true;
  }
  return obtenerInfoAula(aula).claveSede === sede;
}
