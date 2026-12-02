import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { BehaviorSubject, Observable } from 'rxjs';
import { Horario } from '../models/horario.model';
import { Reprogramacion } from '../models/reprogramacion.model';
import { ResumenCargaDocente } from '../models/persona.model';
import { environment } from '../../environments/environment';
import { AuthService, RolCanonico, RolUsuario, SesionUsuario } from './auth.service';

export type { RolUsuario, RolCanonico, SesionUsuario };

export interface DisponibilidadPresencial {
  totalEstudiantes: number;
  disponibles: number;
  conCruce: number;
  porcentajeAsistencia: number;
  estudiantesConCruce: string[];
}

export interface OpcionRecuperacion {
  fecha: string;
  dia: string;
  horaInicio: string;
  horaFin: string;
  aulaSugerida: string;
  porcentajeAsistencia: number;
  recomendada: boolean;
}

export interface ConfirmacionReprogramacion {
  solicitudNumero: string;
  estado: string;
  mensaje: string;
  docenteNombre?: string;
  reprogramacion: Reprogramacion;
  fechaRegistro: string;
  disponibilidadPresencial?: DisponibilidadPresencial | null;
}

export interface Matricula {
  id?: number;
  estudianteCodigo: string;
  curso: string;
}

export interface CursoPreseleccionado {
  docenteCodigo: string;
  curso: string;
  horario?: Horario;
}

export interface BorradorReprogramacion {
  docenteCodigo: string;
  curso: string;
  fecha: string;
  horaInicio: string;
  horaFin: string;
  aula?: string;
  motivo?: string;
  sedeFiltro?: string;
  salonFiltro?: string;
}

export interface EstadoConsultaGuardado {
  tipo: 'docente' | 'estudiante';
  codigo: string;
}

@Injectable({ providedIn: 'root' })
export class HorarioService {
  private readonly api = `${environment.apiBase}/horarios`;

  private readonly ultimaReprogramacionSubject = new BehaviorSubject<Reprogramacion | null>(null);
  readonly ultimaReprogramacion$ = this.ultimaReprogramacionSubject.asObservable();

  private readonly ultimaConfirmacionSubject = new BehaviorSubject<ConfirmacionReprogramacion | null>(null);
  readonly ultimaConfirmacion$ = this.ultimaConfirmacionSubject.asObservable();

  readonly rolActivo$: Observable<RolUsuario>;
  readonly sesionActiva$: Observable<SesionUsuario | null>;

  private readonly cursoPreseleccionadoSubject = new BehaviorSubject<CursoPreseleccionado | null>(null);
  readonly cursoPreseleccionado$ = this.cursoPreseleccionadoSubject.asObservable();

  private readonly borradorReprogramacionSubject = new BehaviorSubject<BorradorReprogramacion | null>(null);
  private readonly estadoConsultaSubject = new BehaviorSubject<EstadoConsultaGuardado | null>(null);

  constructor(
    private http: HttpClient,
    private authService: AuthService
  ) {
    this.rolActivo$ = this.authService.rolActivo$;
    this.sesionActiva$ = this.authService.sesion$;
  }

  loginUnificado(codigo: string, password: string): Observable<SesionUsuario> {
    return this.authService.login(codigo, password);
  }

  obtenerCargaDocente(docenteCodigo: string): Observable<ResumenCargaDocente> {
    return this.http.get<ResumenCargaDocente>(`${this.api}/carga-docente/${encodeURIComponent(docenteCodigo)}`);
  }

  obtenerAsistenciaEstimada(params: {
    codCurso?: string;
    seccion?: string;
    curso?: string;
    fecha: string;
    horaInicio: string;
    horaFin: string;
  }): Observable<DisponibilidadPresencial> {
    let hp = new HttpParams()
      .set('fecha', params.fecha)
      .set('horaInicio', params.horaInicio)
      .set('horaFin', params.horaFin);
    if (params.codCurso) hp = hp.set('codCurso', params.codCurso);
    if (params.seccion) hp = hp.set('seccion', params.seccion);
    if (params.curso) hp = hp.set('curso', params.curso);
    return this.http.get<DisponibilidadPresencial>(`${this.api}/reprogramaciones/asistencia-estimada`, { params: hp });
  }

  setRolActivo(rol: RolUsuario): void {
    this.authService.setRolActivo(rol);
  }

  setBorradorReprogramacion(borrador: BorradorReprogramacion | null): void {
    this.borradorReprogramacionSubject.next(borrador ? { ...borrador } : null);
  }

  getBorradorReprogramacion(): BorradorReprogramacion | null {
    const v = this.borradorReprogramacionSubject.getValue();
    return v ? { ...v } : null;
  }

  setEstadoConsulta(estado: EstadoConsultaGuardado | null): void {
    this.estadoConsultaSubject.next(estado ? { ...estado } : null);
  }

  getEstadoConsulta(): EstadoConsultaGuardado | null {
    const v = this.estadoConsultaSubject.getValue();
    return v ? { ...v } : null;
  }

  setSesionActiva(sesion: SesionUsuario | null): void {
    this.authService.setSesion(sesion);
  }

  getSesionActiva(): SesionUsuario | null {
    return this.authService.getSesion();
  }

  cerrarSesion(): void {
    this.cursoPreseleccionadoSubject.next(null);
    this.borradorReprogramacionSubject.next(null);
    this.estadoConsultaSubject.next(null);
    this.ultimaReprogramacionSubject.next(null);
    this.authService.logout();
  }

  setCursoPreseleccionado(curso: CursoPreseleccionado | null): void {
    this.cursoPreseleccionadoSubject.next(curso);
  }

  consumirCursoPreseleccionado(): CursoPreseleccionado | null {
    const val = this.cursoPreseleccionadoSubject.getValue();
    this.cursoPreseleccionadoSubject.next(null);
    return val;
  }

  horariosDocente(codigo: string): Observable<Horario[]> {
    return this.http.get<Horario[]>(`${this.api}/${encodeURIComponent(codigo)}`);
  }

  listarTodos(): Observable<Horario[]> {
    return this.http.get<Horario[]>(this.api);
  }

  horariosEstudiante(codigo: string): Observable<Horario[]> {
    return this.http.get<Horario[]>(`${this.api}/estudiantes/${encodeURIComponent(codigo)}`);
  }

  reprogramacionesDocente(codigo: string): Observable<Reprogramacion[]> {
    return this.http.get<Reprogramacion[]>(`${this.api}/reprogramaciones/${encodeURIComponent(codigo)}`);
  }

  reprogramacionesEstudiante(codigo: string): Observable<Reprogramacion[]> {
    return this.http.get<Reprogramacion[]>(`${this.api}/reprogramaciones/estudiantes/${encodeURIComponent(codigo)}`);
  }

  listarTodasReprogramaciones(): Observable<Reprogramacion[]> {
    return this.http.get<Reprogramacion[]>(`${this.api}/reprogramaciones`);
  }

  confirmarReprogramacion(id: number, observacion?: string): Observable<Reprogramacion> {
    return this.http.put<Reprogramacion>(`${this.api}/reprogramaciones/${id}/confirmar`, {
      observacion: observacion ?? ''
    });
  }

  rechazarReprogramacion(id: number, observacion: string): Observable<Reprogramacion> {
    return this.http.put<Reprogramacion>(`${this.api}/reprogramaciones/${id}/rechazar`, { observacion });
  }

  eliminarReprogramacion(id: number): Observable<void> {
    return this.http.delete<void>(`${this.api}/reprogramaciones/${id}`);
  }

  registrarHorarioRegular(h: Horario): Observable<Horario> {
    return this.http.post<Horario>(this.api, h);
  }

  listarMatriculas(): Observable<Matricula[]> {
    return this.http.get<Matricula[]>(`${this.api}/matriculas`);
  }

  registrarMatricula(estudianteCodigo: string, curso: string): Observable<Matricula> {
    return this.http.post<Matricula>(`${this.api}/matriculas`, { estudianteCodigo, curso });
  }

  reprogramar(r: Reprogramacion): Observable<string> {
    return this.http.post(`${this.api}/reprogramaciones`, r, { responseType: 'text' });
  }

  consultarDisponibilidadPresencial(r: Reprogramacion): Observable<DisponibilidadPresencial> {
    return this.http.post<DisponibilidadPresencial>(`${this.api}/disponibilidad-presencial`, r);
  }

  recomendarOpcionesRecuperacion(
    docenteCodigo: string,
    curso: string,
    codCurso?: string,
    seccion?: string
  ): Observable<OpcionRecuperacion[]> {
    let params = new HttpParams()
      .set('docenteCodigo', docenteCodigo.trim().toUpperCase())
      .set('curso', curso.trim());
    if (codCurso?.trim()) {
      params = params.set('codCurso', codCurso.trim());
    }
    if (seccion?.trim()) {
      params = params.set('seccion', seccion.trim());
    }
    return this.http.get<OpcionRecuperacion[]>(`${this.api}/recomendaciones`, { params });
  }

  setUltimaReprogramacion(r: Reprogramacion | null): void {
    this.ultimaReprogramacionSubject.next(r);
  }

  getUltimaReprogramacion(): Reprogramacion | null {
    return this.ultimaReprogramacionSubject.getValue();
  }

  setUltimaConfirmacion(confirmacion: ConfirmacionReprogramacion): void {
    this.ultimaConfirmacionSubject.next(confirmacion);
  }

  getUltimaConfirmacion(): ConfirmacionReprogramacion | null {
    return this.ultimaConfirmacionSubject.getValue();
  }
}
