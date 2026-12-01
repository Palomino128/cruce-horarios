import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { catchError, forkJoin, of } from 'rxjs';
import { HorarioPresencialService } from '../../services/horario-presencial.service';
import { HorarioService } from '../../services/horario.service';
import { CoordinadorService, ListaAlumnosClase } from '../../services/coordinador.service';
import {
  AulaAforo,
  Coordinador,
  HorarioPresencial,
  MODALIDADES_CATALOGO,
  TIPOS_SALON_CATALOGO,
  ValidacionAsignacionResponse,
  clasificarTipoSalon,
  etiquetaModalidad,
  normalizarModalidad
} from '../../models';
import { esAulaVirtual, etiquetaCortaAula, obtenerInfoAula } from '../../utils/sedes-utp.util';

@Component({
  selector: 'app-base-presencial',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './base-presencial.component.html',
  styleUrl: './base-presencial.component.scss'
})
export class BasePresencialComponent implements OnInit {
  readonly dias = ['Lunes', 'Martes', 'Miercoles', 'Jueves', 'Viernes', 'Sabado', 'Domingo'];
  readonly modalidades = MODALIDADES_CATALOGO;
  readonly tiposSalon = TIPOS_SALON_CATALOGO;

  registros: HorarioPresencial[] = [];
  aulasCatalogo: AulaAforo[] = [];
  coordinadores: Coordinador[] = [];

  totalRegistros = 0;
  totalAulas = 0;
  totalSobrecupo = 0;
  totalPresencial = 0;
  totalRemoto = 0;
  totalSemipresencial = 0;
  totalTeoria = 0;
  totalPractica = 0;
  totalElements = 0;
  totalPages = 1;
  page = 0;
  size = 20;

  q = '';
  diaFiltro = '';
  claseFiltro = '';
  carreraFiltro = '';
  modalidadFiltro = '';
  tipoSalonFiltro = '';
  soloSobrecupo = false;

  cargando = false;
  error = '';

  // Modal de lista de alumnos inscritos en la clase
  modalAlumnos: ListaAlumnosClase | null = null;
  cargandoAlumnos = false;
  errorAlumnos = '';

  // Validador interactivo de disponibilidad y capacidad (INSCRITOS <= AFORO)
  valClase = 'A0102';
  valDia = 'Lunes';
  valHoraInicio = '07:00';
  valHoraFin = '08:30';
  valInscritos = 20;
  validando = false;
  resultadoValidacion: ValidacionAsignacionResponse | null = null;

  constructor(
    private hpService: HorarioPresencialService,
    private horarioService: HorarioService,
    private coordinadorService: CoordinadorService,
    private cdr: ChangeDetectorRef
  ) { }

  ngOnInit(): void {
    const sesion = this.horarioService.getSesionActiva();
    if (sesion?.carrera) {
      this.carreraFiltro = sesion.carrera;
    }
    this.cargando = true;
    forkJoin({
      pagina: this.hpService.listar({ carrera: this.carreraFiltro, page: 0, size: this.size }).pipe(catchError(() => of(null))),
      aulas: this.hpService.listarAulas().pipe(catchError(() => of([] as AulaAforo[]))),
      coordinadores: this.coordinadorService.listarCoordinadores().pipe(catchError(() => of([] as Coordinador[])))
    }).subscribe(({ pagina, aulas, coordinadores }) => {
      this.cargando = false;
      this.aulasCatalogo = aulas;
      this.coordinadores = coordinadores;
      if (pagina) {
        this.aplicarPagina(pagina);
      } else {
        this.error = 'No se pudo cargar la base de horarios presenciales desde http://localhost:8082.';
      }
      this.cdr.markForCheck();
    });
  }

  get coordinadorSeleccionado(): Coordinador | null {
    if (!this.carreraFiltro) return null;
    const target = this.carreraFiltro.trim().toLowerCase();
    return this.coordinadores.find(c => c.carrera.trim().toLowerCase() === target) ?? null;
  }

  buscar(resetPage = true): void {
    if (resetPage) {
      this.page = 0;
    }
    this.cargando = true;
    this.error = '';
    this.hpService.listar({
      q: this.q,
      dia: this.diaFiltro,
      clase: this.claseFiltro,
      carrera: this.carreraFiltro,
      modalidad: this.modalidadFiltro,
      tipoSalon: this.tipoSalonFiltro,
      soloSobrecupo: this.soloSobrecupo,
      page: this.page,
      size: this.size
    }).subscribe({
      next: pagina => {
        this.cargando = false;
        this.aplicarPagina(pagina);
        this.cdr.markForCheck();
      },
      error: () => {
        this.cargando = false;
        this.error = 'Error al consultar la base de horarios presenciales.';
        this.cdr.markForCheck();
      }
    });
  }

  limpiarFiltros(): void {
    this.q = '';
    this.diaFiltro = '';
    this.claseFiltro = '';
    this.carreraFiltro = '';
    this.modalidadFiltro = '';
    this.tipoSalonFiltro = '';
    this.soloSobrecupo = false;
    this.buscar(true);
  }

  verAlumnosDeClase(h: HorarioPresencial): void {
    this.cargandoAlumnos = true;
    this.errorAlumnos = '';
    this.modalAlumnos = null;
    const req$ = h.id
      ? this.coordinadorService.obtenerAlumnosPorHorarioId(h.id)
      : this.coordinadorService.obtenerAlumnosDeClase(h.codCurso, h.seccion || '');

    req$.subscribe({
      next: data => {
        this.cargandoAlumnos = false;
        this.modalAlumnos = data;
        this.cdr.markForCheck();
      },
      error: () => {
        this.cargandoAlumnos = false;
        this.errorAlumnos = `No se pudo cargar la lista de alumnos inscritos para ${h.codCurso} (Sec. ${h.seccion || '—'}).`;
        this.cdr.markForCheck();
      }
    });
  }

  cerrarModalAlumnos(): void {
    this.modalAlumnos = null;
    this.cargandoAlumnos = false;
    this.errorAlumnos = '';
  }

  cambiarPagina(delta: number): void {
    const next = this.page + delta;
    if (next >= 0 && next < this.totalPages) {
      this.page = next;
      this.buscar(false);
    }
  }

  validarCapacidadYDisponibilidad(): void {
    if (!this.valClase.trim()) {
      return;
    }
    this.validando = true;
    this.resultadoValidacion = null;
    this.hpService.validarAsignacion({
      clase: this.valClase.trim().toUpperCase(),
      diaClase: this.valDia,
      horaInicio: this.valHoraInicio,
      horaFin: this.valHoraFin,
      inscritos: Number(this.valInscritos) || 0
    }).subscribe({
      next: res => {
        this.validando = false;
        this.resultadoValidacion = res;
        this.cdr.markForCheck();
      },
      error: () => {
        this.validando = false;
        this.cdr.markForCheck();
      }
    });
  }

  usarAulaSugerida(aula: AulaAforo): void {
    this.valClase = aula.clase;
    this.validarCapacidadYDisponibilidad();
  }

  cargarEnValidador(h: HorarioPresencial): void {
    this.valClase = h.clase || 'A0102';
    this.valDia = h.diaClase || 'Lunes';
    this.valHoraInicio = this.hora(h.horaInicio);
    this.valHoraFin = this.hora(h.horaFin);
    this.valInscritos = h.inscritos ?? 20;
    this.validarCapacidadYDisponibilidad();
  }

  porcentajeOcupacion(h: HorarioPresencial): number {
    if (!h.aforo || h.aforo <= 0 || h.inscritos == null) {
      return 0;
    }
    return Math.min(100, Math.round((h.inscritos * 100) / h.aforo));
  }

  tieneSobrecupo(h: HorarioPresencial): boolean {
    return h.inscritos != null && h.aforo != null && h.inscritos > h.aforo;
  }

  cuposLibres(h: HorarioPresencial): number {
    if (h.aforo == null || h.inscritos == null) return 0;
    return Math.max(0, h.aforo - h.inscritos);
  }

  modalidadClave(h: HorarioPresencial): string {
    return normalizarModalidad(h.modalidad);
  }

  modalidadEtiqueta(modalidad?: string | null): string {
    return etiquetaModalidad(modalidad);
  }

  tipoSalonClave(h: HorarioPresencial): 'TEORIA' | 'PRACTICA' {
    if (h.tipoSalon === 'PRACTICA') return 'PRACTICA';
    if (h.tipoSalon === 'TEORIA') return 'TEORIA';
    return clasificarTipoSalon(h.tipoClase);
  }

  esVirtual(clase?: string | null): boolean {
    return esAulaVirtual(clase);
  }

  ubicacionAula(clase?: string | null): string {
    return etiquetaCortaAula(clase);
  }

  esSubterranea(clase?: string | null): boolean {
    return obtenerInfoAula(clase).esSubterranea;
  }

  hora(val?: string | null): string {
    return (val ?? '').slice(0, 5);
  }

  private aplicarPagina(pagina: {
    content: HorarioPresencial[];
    totalElements: number;
    totalPages: number;
    page: number;
    totalRegistros: number;
    totalSobrecupo: number;
    totalAulas: number;
    totalPresencial?: number;
    totalRemoto?: number;
    totalSemipresencial?: number;
    totalTeoria?: number;
    totalPractica?: number;
  }): void {
    this.registros = pagina.content;
    this.totalElements = pagina.totalElements;
    this.totalPages = Math.max(1, pagina.totalPages);
    this.page = pagina.page;
    this.totalRegistros = pagina.totalRegistros;
    this.totalSobrecupo = pagina.totalSobrecupo;
    this.totalAulas = pagina.totalAulas;
    this.totalPresencial = pagina.totalPresencial ?? this.totalPresencial;
    this.totalRemoto = pagina.totalRemoto ?? this.totalRemoto;
    this.totalSemipresencial = pagina.totalSemipresencial ?? this.totalSemipresencial;
    this.totalTeoria = pagina.totalTeoria ?? this.totalTeoria;
    this.totalPractica = pagina.totalPractica ?? this.totalPractica;
  }
}
