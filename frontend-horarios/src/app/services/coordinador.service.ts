import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Coordinador } from '../models';
import { environment } from '../../environments/environment';

export interface AlumnoInscrito {
  numero: number;
  codigo: string;
  nombreCompleto: string;
}

export interface ListaAlumnosClase {
  codCurso: string;
  curso: string;
  seccion: string;
  carrera: string;
  clase: string | null;
  modalidad: string | null;
  tipoClase: string | null;
  tipoSalon: string | null;
  aforo: number | null;
  inscritos: number;
  docenteCodigo: string | null;
  docenteNombre: string | null;
  coordinadorCodigo: string | null;
  coordinadorNombre: string | null;
  coordinadorCorreo: string | null;
  alumnos: AlumnoInscrito[];
}

@Injectable({ providedIn: 'root' })
export class CoordinadorService {
  private readonly coordApi = `${environment.apiBase}/coordinadores`;
  private readonly matApi = `${environment.apiBase}/matriculas`;

  constructor(private http: HttpClient) {}

  listarCoordinadores(): Observable<Coordinador[]> {
    return this.http.get<Coordinador[]>(this.coordApi);
  }

  buscarPorCarrera(carrera: string): Observable<Coordinador> {
    return this.http.get<Coordinador>(`${this.coordApi}/carrera/${encodeURIComponent(carrera)}`);
  }

  obtenerAlumnosDeClase(codCurso: string, seccion: string): Observable<ListaAlumnosClase> {
    return this.http.get<ListaAlumnosClase>(
      `${this.matApi}/curso/${encodeURIComponent(codCurso)}/seccion/${encodeURIComponent(seccion)}`
    );
  }

  obtenerAlumnosPorHorarioId(horarioId: number): Observable<ListaAlumnosClase> {
    return this.http.get<ListaAlumnosClase>(`${this.matApi}/horario/${horarioId}`);
  }
}
