import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  AulaAforo,
  HorarioPresencialPage,
  SalonDetalle,
  ValidacionAsignacionRequest,
  ValidacionAsignacionResponse
} from '../models';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class HorarioPresencialService {
  private readonly api = `${environment.apiBase}/horarios-presenciales`;
  private readonly salonesApi = `${environment.apiBase}/salones`;

  constructor(private http: HttpClient) {}

  listar(params: {
    q?: string;
    dia?: string;
    clase?: string;
    carrera?: string;
    modalidad?: string;
    tipoSalon?: string;
    soloSobrecupo?: boolean;
    page?: number;
    size?: number;
  }): Observable<HorarioPresencialPage> {
    let httpParams = new HttpParams()
      .set('page', String(params.page ?? 0))
      .set('size', String(params.size ?? 20));
    if (params.q?.trim()) {
      httpParams = httpParams.set('q', params.q.trim());
    }
    if (params.dia?.trim()) {
      httpParams = httpParams.set('dia', params.dia.trim());
    }
    if (params.clase?.trim()) {
      httpParams = httpParams.set('clase', params.clase.trim());
    }
    if (params.carrera?.trim()) {
      httpParams = httpParams.set('carrera', params.carrera.trim());
    }
    if (params.modalidad?.trim()) {
      httpParams = httpParams.set('modalidad', params.modalidad.trim());
    }
    if (params.tipoSalon?.trim()) {
      httpParams = httpParams.set('tipoSalon', params.tipoSalon.trim());
    }
    if (params.soloSobrecupo) {
      httpParams = httpParams.set('soloSobrecupo', 'true');
    }
    return this.http.get<HorarioPresencialPage>(this.api, { params: httpParams });
  }

  listarAulas(): Observable<AulaAforo[]> {
    return this.http.get<AulaAforo[]>(`${this.api}/aulas`);
  }

  listarAulasLibres(params: {
    dia: string;
    horaInicio: string;
    horaFin: string;
    inscritos?: number;
    tipoSalon?: string;
    virtual?: boolean;
  }): Observable<AulaAforo[]> {
    let httpParams = new HttpParams()
      .set('dia', params.dia)
      .set('horaInicio', params.horaInicio)
      .set('horaFin', params.horaFin)
      .set('inscritos', String(params.inscritos ?? 0))
      .set('virtual', String(Boolean(params.virtual)));
    if (params.tipoSalon) {
      httpParams = httpParams.set('tipoSalon', params.tipoSalon);
    }
    return this.http.get<AulaAforo[]>(`${this.api}/aulas-libres`, { params: httpParams });
  }

  listarSalones(modalidad?: string, tipo?: string): Observable<SalonDetalle[]> {
    let httpParams = new HttpParams();
    if (modalidad?.trim()) {
      httpParams = httpParams.set('modalidad', modalidad.trim());
    }
    if (tipo?.trim()) {
      httpParams = httpParams.set('tipo', tipo.trim());
    }
    return this.http.get<SalonDetalle[]>(this.salonesApi, { params: httpParams });
  }

  validarAsignacion(req: ValidacionAsignacionRequest): Observable<ValidacionAsignacionResponse> {
    return this.http.post<ValidacionAsignacionResponse>(`${this.api}/validar-asignacion`, req);
  }
}
