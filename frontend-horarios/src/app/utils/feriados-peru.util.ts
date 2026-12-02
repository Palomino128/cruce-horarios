export interface FeriadoPeru {
  fechaIso: string; // YYYY-MM-DD
  nombre: string;
  ambito: 'Perú' | 'Arequipa';
}

const FERIADOS_FIJOS: Array<{ mmdd: string; nombre: string; ambito: 'Perú' | 'Arequipa' }> = [
  { mmdd: '01-01', nombre: 'Año Nuevo', ambito: 'Perú' },
  { mmdd: '05-01', nombre: 'Día del Trabajo', ambito: 'Perú' },
  { mmdd: '06-07', nombre: 'Batalla de Arica y Día de la Bandera', ambito: 'Perú' },
  { mmdd: '06-29', nombre: 'San Pedro y San Pablo', ambito: 'Perú' },
  { mmdd: '07-23', nombre: 'Día de la Fuerza Aérea del Perú', ambito: 'Perú' },
  { mmdd: '07-28', nombre: 'Fiestas Patrias', ambito: 'Perú' },
  { mmdd: '07-29', nombre: 'Fiestas Patrias', ambito: 'Perú' },
  { mmdd: '08-06', nombre: 'Batalla de Junín', ambito: 'Perú' },
  { mmdd: '08-15', nombre: 'Aniversario de Arequipa', ambito: 'Arequipa' },
  { mmdd: '08-30', nombre: 'Santa Rosa de Lima', ambito: 'Perú' },
  { mmdd: '10-08', nombre: 'Combate de Angamos', ambito: 'Perú' },
  { mmdd: '11-01', nombre: 'Día de Todos los Santos', ambito: 'Perú' },
  { mmdd: '12-08', nombre: 'Inmaculada Concepción', ambito: 'Perú' },
  { mmdd: '12-09', nombre: 'Batalla de Ayacucho', ambito: 'Perú' },
  { mmdd: '12-25', nombre: 'Navidad', ambito: 'Perú' }
];

const FERIADOS_MOVILES: Record<string, { nombre: string; ambito: 'Perú' | 'Arequipa' }> = {
  '2025-04-17': { nombre: 'Jueves Santo', ambito: 'Perú' },
  '2025-04-18': { nombre: 'Viernes Santo', ambito: 'Perú' },
  '2026-04-02': { nombre: 'Jueves Santo', ambito: 'Perú' },
  '2026-04-03': { nombre: 'Viernes Santo', ambito: 'Perú' },
  '2027-03-25': { nombre: 'Jueves Santo', ambito: 'Perú' },
  '2027-03-26': { nombre: 'Viernes Santo', ambito: 'Perú' }
};

export function obtenerFeriado(fechaIso?: string | null): FeriadoPeru | null {
  const clean = (fechaIso ?? '').trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(clean)) {
    return null;
  }
  const movil = FERIADOS_MOVILES[clean];
  if (movil) {
    return { fechaIso: clean, nombre: movil.nombre, ambito: movil.ambito };
  }
  const mmdd = clean.slice(5);
  const fijo = FERIADOS_FIJOS.find(f => f.mmdd === mmdd);
  return fijo ? { fechaIso: clean, nombre: fijo.nombre, ambito: fijo.ambito } : null;
}

export function listarFeriadosDelAnio(anio: number): FeriadoPeru[] {
  const lista: FeriadoPeru[] = FERIADOS_FIJOS.map(f => ({
    fechaIso: `${anio}-${f.mmdd}`,
    nombre: f.nombre,
    ambito: f.ambito
  }));
  for (const [fechaIso, info] of Object.entries(FERIADOS_MOVILES)) {
    if (fechaIso.startsWith(`${anio}-`)) {
      lista.push({ fechaIso, nombre: info.nombre, ambito: info.ambito });
    }
  }
  return lista.sort((a, b) => a.fechaIso.localeCompare(b.fechaIso));
}

export function obtenerProximoFeriado(desdeIso: string): FeriadoPeru | null {
  const anio = Number((desdeIso ?? '').slice(0, 4)) || new Date().getFullYear();
  const candidatos = [...listarFeriadosDelAnio(anio), ...listarFeriadosDelAnio(anio + 1)];
  return candidatos.find(f => f.fechaIso >= desdeIso) ?? null;
}
