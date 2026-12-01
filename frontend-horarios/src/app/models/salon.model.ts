import { Modalidad, TipoSalon } from './catalogos.model';

export interface SalonDetalle {
  codigoAula: string;
  tipoSalon: TipoSalon;
  tipoClaseEjemplo: string;
  modalidad: Modalidad;
  modalidadEtiqueta: string;
  esAulaVirtual?: boolean;
  entornoClase?: string;
  inscritos: number;
  aforo: number;
  cuposDisponibles: number;
  porcentajeOcupacion: number;
  totalClases: number;
}
