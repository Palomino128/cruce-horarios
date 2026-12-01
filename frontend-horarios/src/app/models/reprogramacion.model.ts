import { Modalidad, TipoSalon } from './catalogos.model';

export interface Reprogramacion {
  id?: number;
  codigoSolicitud?: string;
  horarioOrigenId?: number;
  docenteCodigo: string;
  codCurso?: string;
  curso: string;
  seccion?: string;
  fechaOriginal?: string;
  fecha: string;
  horaInicio: string;
  horaFin: string;
  aula?: string;
  esAulaVirtual?: boolean;
  entornoClase?: string;
  modalidad?: Modalidad | string;
  tipoClase?: string;
  tipoSalon?: TipoSalon | string;
  cantidadAlumnos?: number;
  aforoSalon?: number;
  estado?: string;
  motivo?: string;
  observacionCoordinador?: string;
  porcentajeAsistencia?: number;
  semanaAcademica?: number;
}

export interface ConstanciaRecuperacion {
  codigoSolicitud: string;
  estado: string;
  fechaEmision: string;
  docenteCodigo: string;
  docenteNombre: string;
  codCurso?: string;
  curso: string;
  seccion?: string;
  modalidad: string;
  tipoSalon: string;
  tipoClase?: string;
  aulaAsignada: string;
  ubicacionAula?: string;
  cantidadAlumnos?: number | null;
  aforoSalon?: number | null;
  porcentajeAsistencia?: number | null;
  fechaRecuperacion: string;
  horaInicio: string;
  horaFin: string;
  motivo?: string;
  observacionCoordinador?: string;
}
