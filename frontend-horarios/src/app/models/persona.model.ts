export type RolUsuario = 'Coordinador Académico' | 'Docente' | 'Estudiante';
export type TipoContratoDocente = 'TIEMPO_PARCIAL' | 'TIEMPO_COMPLETO';

export interface Docente {
  id?: number;
  codigo: string;
  nombres: string;
  apellidos: string;
  nombreCompleto?: string;
  tipoContrato?: TipoContratoDocente;
  tipoContratoEtiqueta?: string;
  horasMinimasSemanales?: number;
  horasMaximasSemanales?: number;
}

export interface ResumenCargaDocente {
  docenteCodigo: string;
  tipoContrato: TipoContratoDocente;
  tipoContratoEtiqueta: string;
  horasMinimas: number;
  horasMaximas: number;
  horasRegularesSemana: number;
  horasRecuperacion: number;
  cargaTotal: number;
  margenDisponible: number;
  excedeLimite: boolean;
  fueraDeRango: boolean;
  alertaContrato: string;
}

export interface Estudiante {
  id?: number;
  codigo: string;
  nombres: string;
  apellidos: string;
  nombreCompleto?: string;
  carrera?: string;
}

export interface Coordinador {
  id?: number;
  codigo: string;
  nombreCompleto: string;
  correo: string;
  carrera: string;
}

export interface UsuarioSesion {
  rol: RolUsuario;
  codigo: string;
  nombres: string;
  apellidos: string;
  carrera?: string;
}
