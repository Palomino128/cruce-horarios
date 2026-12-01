import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, tap } from 'rxjs';
import { environment } from '../../environments/environment';

export type RolUsuario = 'Coordinador Académico' | 'Docente' | 'Estudiante';
export type RolCanonico = 'COORDINADOR' | 'DOCENTE' | 'ESTUDIANTE';

export interface SesionUsuario {
  rol: RolUsuario;
  rolCanonico?: RolCanonico;
  codigo: string;
  nombres: string;
  apellidos: string;
  carrera?: string;
  token?: string;
}

export interface AvisoSeguridad {
  tipo: 'warning' | 'danger';
  titulo: string;
  mensaje: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private static readonly STORAGE_KEY = 'sesion_horarios_utp';
  private readonly authApi = `${environment.apiBase}/auth`;

  private readonly sesionSubject = new BehaviorSubject<SesionUsuario | null>(null);
  readonly sesion$ = this.sesionSubject.asObservable();

  private readonly rolActivoSubject = new BehaviorSubject<RolUsuario>('Coordinador Académico');
  readonly rolActivo$ = this.rolActivoSubject.asObservable();

  private readonly avisoSeguridadSubject = new BehaviorSubject<AvisoSeguridad | null>(null);
  readonly avisoSeguridad$ = this.avisoSeguridadSubject.asObservable();

  constructor(private http: HttpClient) {
    const sesionGuardada = this.leerSesionStorage();
    if (sesionGuardada) {
      const normalizada = this.normalizarSesion(sesionGuardada);
      this.sesionSubject.next(normalizada);
      this.rolActivoSubject.next(normalizada.rol);
    }
  }

  login(codigo: string, password: string): Observable<SesionUsuario> {
    this.limpiarAvisoSeguridad();
    return this.http
      .post<SesionUsuario>(`${this.authApi}/login`, {
        codigo: codigo.trim().toUpperCase(),
        password
      })
      .pipe(tap(sesion => this.setSesion(sesion)));
  }

  setSesion(sesion: SesionUsuario | null): void {
    if (!sesion) {
      this.sesionSubject.next(null);
      this.eliminarSesionStorage();
      return;
    }
    const normalizada = this.normalizarSesion(sesion);
    this.sesionSubject.next(normalizada);
    this.rolActivoSubject.next(normalizada.rol);
    this.guardarSesionStorage(normalizada);
  }

  getSesion(): SesionUsuario | null {
    return this.sesionSubject.getValue();
  }

  getToken(): string | null {
    const token = this.sesionSubject.getValue()?.token;
    return token && token.trim().length > 0 ? token.trim() : null;
  }

  getCodigoUsuario(): string | null {
    return this.sesionSubject.getValue()?.codigo ?? null;
  }

  getNombreCompleto(): string {
    const s = this.sesionSubject.getValue();
    if (!s) {
      return '';
    }
    return `${s.nombres ?? ''} ${s.apellidos ?? ''}`.trim() || s.codigo;
  }

  getRol(): RolCanonico | null {
    const s = this.sesionSubject.getValue();
    return s ? AuthService.normalizarRolCanonico(s.rolCanonico ?? s.rol) : null;
  }

  getRolEtiqueta(): RolUsuario | null {
    return this.sesionSubject.getValue()?.rol ?? null;
  }

  isAuthenticated(): boolean {
    const s = this.sesionSubject.getValue();
    return Boolean(s && s.codigo && s.token);
  }

  hasAnyRole(...roles: Array<RolCanonico | RolUsuario>): boolean {
    const rolActual = this.getRol();
    if (!rolActual) {
      return false;
    }
    return roles.some(r => AuthService.normalizarRolCanonico(r) === rolActual);
  }

  puedeGestionarReprogramaciones(): boolean {
    return this.hasAnyRole('DOCENTE', 'COORDINADOR');
  }

  setRolActivo(rol: RolUsuario): void {
    this.rolActivoSubject.next(rol);
  }

  notificarAvisoSeguridad(aviso: AvisoSeguridad): void {
    this.avisoSeguridadSubject.next(aviso);
  }

  limpiarAvisoSeguridad(): void {
    this.avisoSeguridadSubject.next(null);
  }

  logout(motivo?: string): void {
    this.sesionSubject.next(null);
    this.rolActivoSubject.next('Coordinador Académico');
    this.eliminarSesionStorage();
    if (motivo) {
      this.avisoSeguridadSubject.next({
        tipo: 'warning',
        titulo: 'Sesión finalizada',
        mensaje: motivo
      });
    } else {
      this.avisoSeguridadSubject.next(null);
    }
  }

  static normalizarRolCanonico(rol?: string | null): RolCanonico {
    const norm = (rol ?? '').trim().toUpperCase();
    if (norm.includes('COORDINADOR')) {
      return 'COORDINADOR';
    }
    if (norm.includes('DOCENTE')) {
      return 'DOCENTE';
    }
    return 'ESTUDIANTE';
  }

  private normalizarSesion(sesion: SesionUsuario): SesionUsuario {
    const rolCanonico = AuthService.normalizarRolCanonico(sesion.rolCanonico ?? sesion.rol);
    const rolEtiqueta: RolUsuario =
      rolCanonico === 'COORDINADOR'
        ? 'Coordinador Académico'
        : rolCanonico === 'DOCENTE'
          ? 'Docente'
          : 'Estudiante';
    return {
      ...sesion,
      rol: rolEtiqueta,
      rolCanonico
    };
  }

  private leerSesionStorage(): SesionUsuario | null {
    try {
      const raw = typeof sessionStorage !== 'undefined'
        ? sessionStorage.getItem(AuthService.STORAGE_KEY)
        : null;
      return raw ? (JSON.parse(raw) as SesionUsuario) : null;
    } catch {
      return null;
    }
  }

  private guardarSesionStorage(sesion: SesionUsuario): void {
    try {
      if (typeof sessionStorage !== 'undefined') {
        sessionStorage.setItem(AuthService.STORAGE_KEY, JSON.stringify(sesion));
      }
    } catch {
      // Ignora restricciones de almacenamiento del navegador
    }
  }

  private eliminarSesionStorage(): void {
    try {
      if (typeof sessionStorage !== 'undefined') {
        sessionStorage.removeItem(AuthService.STORAGE_KEY);
      }
    } catch {
      // Ignora restricciones de almacenamiento del navegador
    }
  }
}
