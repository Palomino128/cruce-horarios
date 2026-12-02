import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, EMPTY, merge, of, Subject, timer } from 'rxjs';
import { catchError, map, switchMap } from 'rxjs/operators';
import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';

export interface NotificacionItem {
  id: number;
  destinatarioCodigo: string;
  destinatarioRol: string;
  tipo: 'SOLICITUD' | 'CONFIRMADA' | 'RECHAZADA' | string;
  titulo: string;
  mensaje: string;
  reprogramacionId?: number;
  leida: boolean;
  creadaEn: string;
}

@Injectable({ providedIn: 'root' })
export class NotificacionService {
  private readonly api = `${environment.apiBase}/api/notificaciones`;
  private readonly refrescar$ = new Subject<void>();
  private readonly listaSubject = new BehaviorSubject<NotificacionItem[]>([]);
  private readonly nuevaAlertaSubject = new Subject<NotificacionItem>();

  private idsVistos = new Set<number>();
  private cargaInicialLista = false;

  readonly notificaciones$ = this.listaSubject.asObservable();
  readonly noLeidas$ = this.notificaciones$.pipe(
    map(items => items.filter(n => !n.leida).length)
  );
  readonly nuevaAlerta$ = this.nuevaAlertaSubject.asObservable();

  constructor(private http: HttpClient, private authService: AuthService) {
    this.authService.sesion$
      .pipe(
        switchMap(sesion => {
          this.idsVistos.clear();
          this.cargaInicialLista = false;
          if (!sesion) {
            this.listaSubject.next([]);
            return EMPTY;
          }
          return merge(timer(0, 4000), this.refrescar$).pipe(
            switchMap(() =>
              this.http
                .get<NotificacionItem[]>(`${this.api}/mias`)
                .pipe(catchError(() => of([] as NotificacionItem[])))
            )
          );
        })
      )
      .subscribe(lista => {
        if (this.cargaInicialLista) {
          for (const n of lista) {
            if (!n.leida && !this.idsVistos.has(n.id)) {
              this.nuevaAlertaSubject.next(n);
            }
          }
        }
        for (const n of lista) {
          this.idsVistos.add(n.id);
        }
        this.cargaInicialLista = true;
        this.listaSubject.next(lista);
      });
  }

  refrescarAhora(): void {
    this.refrescar$.next();
  }

  marcarLeida(id: number): void {
    const actual = this.listaSubject.getValue().map(n => (n.id === id ? { ...n, leida: true } : n));
    this.listaSubject.next(actual);
    this.http.put<void>(`${this.api}/${id}/leer`, {}).pipe(catchError(() => of(void 0))).subscribe();
  }

  marcarTodasLeidas(): void {
    const actual = this.listaSubject.getValue().map(n => ({ ...n, leida: true }));
    this.listaSubject.next(actual);
    this.http.put<void>(`${this.api}/leer-todas`, {}).pipe(catchError(() => of(void 0))).subscribe();
  }
}
