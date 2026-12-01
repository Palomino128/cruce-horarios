import { Modalidad, TipoSalon } from './catalogos.model';

export interface Horario {
  id?: number;
  docenteCodigo: string;
  codCurso?: string;
  curso: string;
  seccion?: string;
  carrera?: string;
  dia: string;
  horaInicio: string;
  horaFin: string;
  horasProg?: number;
  aula?: string;
  modalidad?: Modalidad | string;
  tipoClase?: string;
  tipoSalon?: TipoSalon | string;
  inscritos?: number;
  aforo?: number;
}
