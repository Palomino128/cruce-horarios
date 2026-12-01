export type Modalidad = 'PRESENCIAL' | 'REMOTO' | 'SEMIPRESENCIAL';
export type TipoSalon = 'TEORIA' | 'PRACTICA';
export type EstadoReprogramacion = 'PENDIENTE' | 'APROBADA' | 'RECHAZADA';

export const MODALIDAD_ETIQUETAS: Record<Modalidad, string> = {
  PRESENCIAL: 'Presencial',
  REMOTO: 'Remoto',
  SEMIPRESENCIAL: 'Semiremoto / Semipresencial'
};

export const TIPO_SALON_ETIQUETAS: Record<TipoSalon, string> = {
  TEORIA: 'Teoría',
  PRACTICA: 'Práctica'
};

export const MODALIDADES_CATALOGO: Array<{ clave: Modalidad; etiqueta: string }> = [
  { clave: 'PRESENCIAL', etiqueta: 'Presencial' },
  { clave: 'REMOTO', etiqueta: 'Remoto' },
  { clave: 'SEMIPRESENCIAL', etiqueta: 'Semiremoto / Semipresencial' }
];

export const TIPOS_SALON_CATALOGO: Array<{ clave: TipoSalon; etiqueta: string }> = [
  { clave: 'TEORIA', etiqueta: 'Teoría' },
  { clave: 'PRACTICA', etiqueta: 'Práctica' }
];

export function normalizarModalidad(valor?: string | null): Modalidad {
  const norm = (valor ?? '').trim().toUpperCase();
  if (norm.includes('SEMI')) return 'SEMIPRESENCIAL';
  if (norm.includes('REMOT') || norm.includes('VIRT')) return 'REMOTO';
  return 'PRESENCIAL';
}

export function etiquetaModalidad(valor?: string | null): string {
  return MODALIDAD_ETIQUETAS[normalizarModalidad(valor)];
}

export function clasificarTipoSalon(tipoClase?: string | null): TipoSalon {
  const norm = (tipoClase ?? '').trim().toUpperCase();
  if (norm.includes('PRACT') || norm.includes('PRÁCT') || norm.includes('LAB')) {
    return 'PRACTICA';
  }
  return 'TEORIA';
}
