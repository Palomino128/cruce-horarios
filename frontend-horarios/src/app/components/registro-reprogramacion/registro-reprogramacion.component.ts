import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { Location } from '@angular/common';
import { FormsModule, NgForm } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { forkJoin, of, Subject, Subscription } from 'rxjs';
import { catchError, debounceTime, distinctUntilChanged, map, switchMap } from 'rxjs/operators';
import { DisponibilidadPresencial, HorarioService, OpcionRecuperacion } from '../../services/horario.service';
import { NotificacionService } from '../../services/notificacion.service';
import { DocenteService } from '../../services/docente.service';
import { HorarioPresencialService } from '../../services/horario-presencial.service';
import { CoordinadorService } from '../../services/coordinador.service';
import { PdfExportService } from '../../services/pdf-export.service';
import {
  AulaAforo,
  Coordinador,
  Docente,
  Horario,
  MODALIDADES_CATALOGO,
  Reprogramacion,
  ResumenCargaDocente,
  SalonDetalle,
  TIPOS_SALON_CATALOGO,
  clasificarTipoSalon,
  etiquetaModalidad,
  normalizarModalidad
} from '../../models';
import {
  ClaveSede,
  InfoSede,
  SALONES_PRINCIPALES_UTP,
  SEDES_UTP,
  esAulaVirtual,
  etiquetaCortaAula,
  etiquetaUbicacionAula,
  obtenerInfoAula,
  perteneceASede,
  validarAulaUtp
} from '../../utils/sedes-utp.util';
import { FeriadoPeru, obtenerFeriado, obtenerProximoFeriado } from '../../utils/feriados-peru.util';

type EstadoEnvio = 'idle' | 'enviando' | 'ok' | 'conflicto' | 'error';
type FiltroRecomendacion = 'TODAS' | 'RECOMENDADAS' | 'BAJAS';

interface DiaSemana {
  clave: string;
  nombre: string;
}

interface FranjaHoraria {
  inicio: string;
  fin: string;
  etiqueta: string;
}

export interface OcupacionSalon {
  aula: string;
  curso: string;
  docenteCodigo: string;
  origen: 'Regular' | 'Recuperación';
  semanaAcademica?: number;
}

interface OpcionClasePerdida {
  clave: string;
  semana: number;
  fechaIso: string;
  etiqueta: string;
  horario: Horario;
}

const DIAS_JS = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
const DIAS_ES: Record<string, string> = {
  MONDAY: 'Lunes',
  TUESDAY: 'Martes',
  WEDNESDAY: 'Miércoles',
  THURSDAY: 'Jueves',
  FRIDAY: 'Viernes',
  SATURDAY: 'Sábado',
  SUNDAY: 'Domingo'
};

@Component({
  selector: 'app-registro-reprogramacion',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './registro-reprogramacion.component.html',
  styleUrl: './registro-reprogramacion.component.scss'
})
export class RegistroReprogramacionComponent implements OnInit, OnDestroy {
  private readonly subs = new Subscription();
  private readonly disponibilidadTrigger$ = new Subject<void>();
  private readonly recomendacionesTrigger$ = new Subject<string>();
  private readonly docenteInput$ = new Subject<string>();
  private preseleccionadoHorario: Horario | null = null;
  readonly INTERVALO_MINUTOS = 15;
  readonly HORA_MIN_MINUTOS = 7 * 60;         // 07:00 am
  readonly HORA_MAX_MINUTOS = 22 * 60 + 30;   // 10:30 pm (22:30)
  readonly HORA_MAX_DOMINGO_MINUTOS = 14 * 60; // 02:00 pm (14:00)
  readonly sedesUtp: InfoSede[] = SEDES_UTP;

  readonly reglas = [
    'La hora académica dura 45 minutos (sesiones de 90 min). Horario universitario: Lun–Sáb de 07:00 am a 10:30 pm; Domingos de 07:00 am a 02:00 pm.',
    'Las aulas se distribuyen en 3 sedes UTP: Sede Tacna y Arica (A–B · sótano -1: ej. AS101), Sede Parra 1 (C–G · sótano -1 y -2: ej. CS101, DS201) y Sede Parra 2 (H–I · sótano -1 y -2: ej. HS101, IS202). La letra S después del pabellón indica aula subterránea.',
    'Los alumnos matriculados en el curso (mínimo 15 por sección, sin repetir estudiantes) ya están inscritos; el sistema calcula el porcentaje de asistencia.',
    'El sistema recomienda fechas y horarios con asistencia mayor al 50%, manteniendo visibles todas las opciones (altas y bajas).',
    'El salón seleccionado debe estar disponible en el día y franja solicitados (no se exige separación de 15 minutos entre clases consecutivas).'
  ];

  readonly diasSemana: DiaSemana[] = [
    { clave: 'MONDAY', nombre: 'Lunes' },
    { clave: 'TUESDAY', nombre: 'Martes' },
    { clave: 'WEDNESDAY', nombre: 'Miércoles' },
    { clave: 'THURSDAY', nombre: 'Jueves' },
    { clave: 'FRIDAY', nombre: 'Viernes' },
    { clave: 'SATURDAY', nombre: 'Sábado' },
    { clave: 'SUNDAY', nombre: 'Domingo' }
  ];

  readonly franjas: FranjaHoraria[] = [
    { inicio: '07:00', fin: '08:30', etiqueta: '07:00 – 08:30 (2 h acad.)' },
    { inicio: '08:45', fin: '10:15', etiqueta: '08:45 – 10:15 (2 h acad.)' },
    { inicio: '10:30', fin: '12:00', etiqueta: '10:30 – 12:00 (2 h acad.)' },
    { inicio: '12:15', fin: '13:45', etiqueta: '12:15 – 13:45 (2 h acad.)' },
    { inicio: '14:00', fin: '15:30', etiqueta: '14:00 – 15:30 (2 h acad.)' },
    { inicio: '15:45', fin: '17:15', etiqueta: '15:45 – 17:15 (2 h acad.)' },
    { inicio: '17:30', fin: '19:00', etiqueta: '17:30 – 19:00 (2 h acad.)' },
    { inicio: '19:15', fin: '20:45', etiqueta: '19:15 – 20:45 (2 h acad.)' },
    { inicio: '21:00', fin: '22:30', etiqueta: '21:00 – 22:30 (2 h acad.)' }
  ];

  readonly motivosCatalogo: string[] = [
    'Feriado institucional',
    'Comisión / Evento académico',
    'Licencia / Salud docente',
    'Contingencia técnica o de infraestructura',
    'Acuerdo académico con la sección',
    'Motivo personal'
  ];

  readonly modalidades = MODALIDADES_CATALOGO;
  readonly tiposSalon = TIPOS_SALON_CATALOGO;
  readonly semanasAcademicas = Array.from({ length: 18 }, (_, i) => i + 1);
  salonesDetalleMap: Record<string, SalonDetalle> = {};
  resumenCargaDocente: ResumenCargaDocente | null = null;
  clasePerdidaClave = '';

  modelo: Reprogramacion = this.modeloVacio();

  esSoloEstudiante = false;
  esDocenteEnSesion = false;

  coordinadoresCatalogo: Coordinador[] = [];
  carreraSeleccionada = '';
  docentesCatalogo: Docente[] = [];
  docentesMap: Record<string, Docente> = {};
  horariosCatalogo: Horario[] = [];
  reprogramacionesCatalogo: Reprogramacion[] = [];
  salonesCatalogo: string[] = [...SALONES_PRINCIPALES_UTP];
  aulasAforoMap: Record<string, number> = {};
  aulasExcelSet = new Set<string>();
  horariosDocente: Horario[] = [];
  sesionOrigenId = '';
  sesionSeleccionada: Horario | null = null;
  fechaOriginal = '';
  sesionesEnFechaOriginal: Horario[] = [];

  sedeFiltro: ClaveSede = 'TODAS';
  salonFiltro = 'TODOS';
  readonly fechaMinimaHoy = this.hoyIsoLocal();
  fechaCalendarioTabla = '';

  verificandoDisponibilidad = false;
  disponibilidadPresencial: DisponibilidadPresencial | null = null;
  errorDisponibilidad = '';

  // Opciones recomendadas de fecha y hora (todas visibles: >50% recomendadas y <=50% bajas)
  cargandoRecomendaciones = false;
  opcionesRecuperacion: OpcionRecuperacion[] = [];
  filtroRecomendacion: FiltroRecomendacion = 'TODAS';
  paginaOpciones = 1;
  tamPaginaOpciones = 8;

  cargandoCatalogos = true;
  estado: EstadoEnvio = 'idle';
  mensaje = '';

  // ===== MODAL DE RECUPERACIÓN RÁPIDA DESDE LA TABLA SEMANAL =====
  modalRapidoAbierto = false;
  modalSemanaAcademica = 14;
  modalDiaClave = 'MONDAY';
  modalFecha = '';
  modalHoraInicio = '07:00';
  modalHoraFin = '08:30';
  modalDocenteCodigo = '';
  modalHorariosDocente: Horario[] = [];
  modalCargandoHorarios = false;
  modalSesionClave = '';
  modalSesionSeleccionada: Horario | null = null;
  modalSalonSeleccionado = '';
  modalSalonesDeTabla: string[] | null = null;
  modalSalonesBackend: string[] | null = null;
  modalCargandoSalones = false;
  modalAsistencia: DisponibilidadPresencial | null = null;
  modalCargandoAsistencia = false;
  modalMotivo = '';
  modalEstado: EstadoEnvio = 'idle';
  modalMensaje = '';
  modalConfirmada: Reprogramacion | null = null;
  modalCodigoSolicitud = '';

  constructor(
    private horarioService: HorarioService,
    private notificacionService: NotificacionService,
    private docenteService: DocenteService,
    private horarioPresencialService: HorarioPresencialService,
    private coordinadorService: CoordinadorService,
    private pdfExportService: PdfExportService,
    private router: Router,
    private location: Location,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    const sesion = this.horarioService.getSesionActiva();
    if (!sesion) {
      this.router.navigate(['/login']);
      return;
    }
    if (sesion.rol === 'Estudiante') {
      this.esSoloEstudiante = true;
      this.router.navigate(['/consulta-horario']);
      return;
    }

    this.inicializarFlujosReactivos();

    const preseleccionado = this.horarioService.consumirCursoPreseleccionado();
    const borrador = this.horarioService.getBorradorReprogramacion();

    if (borrador && !preseleccionado) {
      this.modelo = {
        docenteCodigo: borrador.docenteCodigo,
        curso: borrador.curso,
        fecha: borrador.fecha,
        horaInicio: borrador.horaInicio,
        horaFin: borrador.horaFin,
        aula: borrador.aula ?? '',
        motivo: borrador.motivo || this.motivosCatalogo[0]
      };
      this.sedeFiltro = (borrador.sedeFiltro as ClaveSede) || 'TODAS';
      this.salonFiltro = borrador.salonFiltro || 'TODOS';
    }

    if (preseleccionado?.horario) {
      this.preseleccionadoHorario = preseleccionado.horario;
    }

    if (!this.modelo.fecha || this.modelo.fecha < this.fechaMinimaHoy) {
      this.modelo.fecha = this.fechaMinimaHoy;
      this.modelo.horaInicio = '08:45';
      this.modelo.horaFin = '10:15';
    }
    this.fechaCalendarioTabla = this.modelo.fecha;

    if (sesion.rol === 'Docente' && sesion.codigo) {
      this.esDocenteEnSesion = true;
      this.modelo.docenteCodigo = sesion.codigo;
      if (preseleccionado?.docenteCodigo?.toUpperCase() === sesion.codigo.toUpperCase()) {
        this.modelo.curso = preseleccionado.curso;
        if (preseleccionado.horario) {
          this.aplicarSesionOrigen(preseleccionado.horario);
        }
      }
      this.cargarHorariosDocente(!this.modelo.curso);
    } else if (preseleccionado) {
      this.modelo.docenteCodigo = preseleccionado.docenteCodigo;
      this.modelo.curso = preseleccionado.curso;
      if (preseleccionado.horario) {
        this.aplicarSesionOrigen(preseleccionado.horario);
      }
      this.cargarHorariosDocente(false);
    } else if (this.modelo.docenteCodigo) {
      this.cargarHorariosDocente(false);
    }

    if (sesion.carrera) {
      this.carreraSeleccionada = sesion.carrera;
    }

    forkJoin({
      docentes: this.docenteService.listar().pipe(catchError(() => of([] as Docente[]))),
      horarios: this.horarioService.listarTodos().pipe(catchError(() => of([] as Horario[]))),
      reprogramaciones: this.horarioService.listarTodasReprogramaciones().pipe(catchError(() => of([] as Reprogramacion[]))),
      aulasExcel: this.horarioPresencialService.listarAulas().pipe(catchError(() => of([] as AulaAforo[]))),
      salonesDetalle: this.horarioPresencialService.listarSalones().pipe(catchError(() => of([] as SalonDetalle[]))),
      coordinadores: this.coordinadorService.listarCoordinadores().pipe(catchError(() => of([] as Coordinador[])))
    }).subscribe(({ docentes, horarios, reprogramaciones, aulasExcel, salonesDetalle, coordinadores }) => {
      this.coordinadoresCatalogo = coordinadores;
      this.docentesCatalogo = docentes.filter(d => !d.codigo.toUpperCase().startsWith('COORD'));
      this.horariosCatalogo = horarios;
      this.reprogramacionesCatalogo = reprogramaciones;

      const mapa: Record<string, Docente> = {};
      for (const d of this.docentesCatalogo) {
        if (d.codigo) {
          mapa[d.codigo.toUpperCase()] = d;
        }
      }
      this.docentesMap = mapa;

      const aulas = new Set<string>();
      const aforoMap: Record<string, number> = {};
      const excelSet = new Set<string>();
      for (const a of aulasExcel) {
        if (a.clase?.trim()) {
          const cod = a.clase.trim().toUpperCase();
          if (cod === 'A0000' || cod.endsWith('0000')) continue;
          aulas.add(cod);
          excelSet.add(cod);
          if (a.aforo != null) {
            aforoMap[cod] = a.aforo;
          }
        }
      }
      if (!aulas.size) {
        for (const h of horarios) {
          if (h.aula?.trim()) {
            const cod = h.aula.trim().toUpperCase();
            if (cod !== 'A0000' && !cod.endsWith('0000')) {
              aulas.add(cod);
            }
          }
        }
      }
      const detMap: Record<string, SalonDetalle> = {};
      for (const sd of salonesDetalle) {
        if (sd.codigoAula) {
          detMap[sd.codigoAula.toUpperCase()] = sd;
        }
      }
      this.salonesDetalleMap = detMap;
      this.aulasAforoMap = aforoMap;
      this.aulasExcelSet = excelSet;
      this.salonesCatalogo = [...aulas].sort();
      this.cargandoCatalogos = false;

      if (this.modelo.docenteCodigo && this.modelo.curso) {
        this.cargarRecomendaciones();
      }
      this.cdr.markForCheck();
    });
  }

  // ===== VALIDACIONES VISUALES (Modalidad, Rango horario, Aula/Sede, Aforo e Intervalo 15 min) =====

  get esModalidadRemota(): boolean {
    return normalizarModalidad(this.modelo.modalidad) === 'REMOTO';
  }

  get esSesionVirtual(): boolean {
    return esAulaVirtual(this.sesionSeleccionada?.aula)
      || esAulaVirtual(this.modelo.aula)
      || this.esModalidadRemota;
  }

  esVirtualAula(aula?: string | null): boolean {
    return esAulaVirtual(aula);
  }

  claveSesion(h: Horario): string {
    return h.id != null
      ? `ID:${h.id}`
      : `${h.curso}|${h.seccion ?? ''}|${h.dia}|${this.hora(h.horaInicio)}|${this.tipoSalonDeHorario(h)}`;
  }

  tipoSalonDeHorario(h?: Horario | null): 'TEORIA' | 'PRACTICA' {
    if (!h) return 'TEORIA';
    if (h.tipoSalon === 'PRACTICA') return 'PRACTICA';
    if (h.tipoSalon === 'TEORIA') return 'TEORIA';
    return clasificarTipoSalon(h.tipoClase);
  }

  etiquetaOpcionSesion(h: Horario): string {
    const cod = h.codCurso ? `[${h.codCurso}] ` : '';
    const tipo = this.tipoSalonDeHorario(h) === 'PRACTICA' ? 'PRÁCTICA' : 'TEORÍA';
    const sec = h.seccion ? ` — Sección ${h.seccion}` : '';
    const mod = etiquetaModalidad(h.modalidad);
    return `${cod}${h.curso}${sec} | ${this.diaEs(h.dia)} ${this.hora(h.horaInicio)}-${this.hora(h.horaFin)} | ${tipo} (${mod})`;
  }

  etiquetaModalidadTexto(modalidad?: string | null): string {
    return etiquetaModalidad(modalidad);
  }

  get inscritosRequeridos(): number {
    return this.sesionSeleccionada?.inscritos
      ?? this.disponibilidadPresencial?.totalEstudiantes
      ?? this.cursoSeleccionadoInfo?.inscritos
      ?? 0;
  }

  get tipoSalonRequerido(): 'TEORIA' | 'PRACTICA' {
    if (this.sesionSeleccionada) {
      return this.tipoSalonDeHorario(this.sesionSeleccionada);
    }
    return this.modelo.tipoSalon === 'PRACTICA' ? 'PRACTICA' : 'TEORIA';
  }

  get salonesCompatiblesCatalogo(): string[] {
    if (this.esSesionVirtual) {
      return this.salonesCatalogo.filter(s => s.toUpperCase().startsWith('AV'));
    }
    const tipoReq = this.tipoSalonRequerido;
    const minInscritos = this.inscritosRequeridos;
    return this.salonesCatalogo.filter(s => !esAulaVirtual(s) && this.esSalonCompatible(s, tipoReq, minInscritos));
  }

  get salonesDisponiblesCompatibles(): string[] {
    if (this.esSesionVirtual) {
      return this.salonesCatalogo.filter(s => s.toUpperCase().startsWith('AV'));
    }
    const tipoReq = this.tipoSalonRequerido;
    const minInscritos = this.inscritosRequeridos;
    return this.salonesDisponiblesEnFranja.filter(s => !esAulaVirtual(s) && this.esSalonCompatible(s, tipoReq, minInscritos));
  }

  esSalonCompatible(aula: string, tipoReq: 'TEORIA' | 'PRACTICA', minInscritos: number): boolean {
    const cod = (aula ?? '').trim().toUpperCase();
    if (!cod || cod === 'REMOTO' || cod === 'VIRTUAL') return false;
    const det = this.salonesDetalleMap[cod];
    if (det) {
      if (det.tipoSalon && det.tipoSalon.toUpperCase() !== tipoReq) {
        return false;
      }
      if (minInscritos > 0 && det.aforo != null && det.aforo < minInscritos) {
        return false;
      }
      return true;
    }
    const aforo = this.aulasAforoMap[cod];
    if (minInscritos > 0 && aforo != null && aforo < minInscritos) {
      return false;
    }
    return true;
  }

  get opcionesClasePerdida(): OpcionClasePerdida[] {
    if (!this.horariosDocente.length) return [];
    const cursoSel = (this.sesionSeleccionada?.curso ?? this.modelo.curso ?? '').trim().toLowerCase();
    const sesionesCurso = cursoSel
      ? this.horariosDocente.filter(h => (h.curso ?? '').trim().toLowerCase() === cursoSel)
      : this.horariosDocente;
    const base = sesionesCurso.length ? sesionesCurso : this.horariosDocente;
    const semActual = this.calcularSemanaAcademicaDeFecha(this.modelo.fecha || this.proximaFechaParaDia('MONDAY'));
    const semanas = [...new Set([Math.max(1, semActual - 1), semActual, Math.min(18, semActual + 1)])];

    const opciones: OpcionClasePerdida[] = [];
    for (const sem of semanas) {
      for (const h of base) {
        const fechaIso = this.fechaDeSemanaYDia(sem, h.dia);
        const tipoDet = h.tipoClase || (this.tipoSalonDeHorario(h) === 'PRACTICA' ? 'Práctica Presencial' : 'Teoría Presencial');
        const semPad = String(sem).padStart(2, '0');
        opciones.push({
          clave: `${sem}|${this.claveSesion(h)}`,
          semana: sem,
          fechaIso,
          etiqueta: `Semana ${semPad} · ${this.diaEs(h.dia)} ${this.hora(h.horaInicio)} - ${this.hora(h.horaFin)} (${this.fechaEs(fechaIso)}) — ${tipoDet}`,
          horario: h
        });
      }
    }
    return opciones;
  }

  onClasePerdidaChange(clave: string): void {
    this.clasePerdidaClave = clave;
    const op = this.opcionesClasePerdida.find(o => o.clave === clave);
    if (!op) return;
    this.fechaOriginal = op.fechaIso;
    this.modelo.fechaOriginal = op.fechaIso;
    this.aplicarSesionOrigen(op.horario);
  }

  calcularSemanaAcademicaDeFecha(fecha?: string): number {
    if (!fecha) return 14;
    const [y, m, d] = fecha.split('-').map(Number);
    if (!y || !m || !d) return 14;
    const inicio = new Date(2026, 7, 10); // Lunes 10 Ago 2026 (Semana 1 -> 02/12/2026 = Semana 17, fin Semana 18 = 13/12/2026)
    const target = new Date(y, m - 1, d);
    const diffDias = Math.floor((target.getTime() - inicio.getTime()) / (1000 * 60 * 60 * 24));
    const sem = Math.floor(diffDias / 7) + 1;
    return Math.max(1, Math.min(18, sem));
  }

  fechaDeSemanaYDia(semana: number, diaClave: string): string {
    const semClamped = Math.max(1, Math.min(18, Number(semana) || 1));
    const offsetDias: Record<string, number> = {
      MONDAY: 0, TUESDAY: 1, WEDNESDAY: 2, THURSDAY: 3, FRIDAY: 4, SATURDAY: 5, SUNDAY: 6
    };
    const inicio = new Date(2026, 7, 10);
    const d = new Date(inicio.getFullYear(), inicio.getMonth(), inicio.getDate() + (semClamped - 1) * 7 + (offsetDias[diaClave] ?? 0));
    const yyyy = d.getFullYear();
    const mm = String(d.getMonth() + 1).padStart(2, '0');
    const dd = String(d.getDate()).padStart(2, '0');
    return `${yyyy}-${mm}-${dd}`;
  }

  porcentajeCargaDocente(): number {
    if (!this.resumenCargaDocente || this.resumenCargaDocente.horasMaximas <= 0) return 0;
    return Math.min(100, Math.round((this.resumenCargaDocente.cargaTotal * 100) / this.resumenCargaDocente.horasMaximas));
  }

  onSesionOrigenChange(clave: string): void {
    this.sesionOrigenId = clave;
    const encontrada = this.horariosDocente.find(h => this.claveSesion(h) === clave) ?? null;
    this.aplicarSesionOrigen(encontrada);
  }

  onFechaOriginalChange(): void {
    this.modelo.fechaOriginal = this.fechaOriginal || undefined;
    const dia = this.diaDeFecha(this.fechaOriginal);
    if (!dia || !this.horariosDocente.length) {
      this.sesionesEnFechaOriginal = [];
      return;
    }
    const coincidencias = this.horariosDocente.filter(h => h.dia === dia);
    this.sesionesEnFechaOriginal = coincidencias;
    if (coincidencias.length >= 1) {
      this.aplicarSesionOrigen(coincidencias[0]);
    }
  }

  seleccionarSesionDeFechaOriginal(h: Horario): void {
    this.aplicarSesionOrigen(h);
  }

  private aplicarSesionOrigen(h: Horario | null): void {
    this.sesionSeleccionada = h;
    this.sesionOrigenId = h ? this.claveSesion(h) : '';
    this.disponibilidadPresencial = null;

    if (!h) {
      this.modelo.horarioOrigenId = undefined;
      this.modelo.codCurso = undefined;
      this.modelo.curso = '';
      this.modelo.seccion = undefined;
      this.guardarBorrador();
      return;
    }

    const mod = normalizarModalidad(h.modalidad);
    const tipoSalon = this.tipoSalonDeHorario(h);
    const tipoClase = h.tipoClase?.trim()
      || (tipoSalon === 'PRACTICA'
        ? (mod === 'REMOTO' ? 'Práctica Remoto' : 'Práctica Presencial')
        : (mod === 'REMOTO' ? 'Teoría Remoto' : 'Teoría Presencial'));

    this.modelo.horarioOrigenId = h.id;
    this.modelo.codCurso = h.codCurso;
    this.modelo.curso = h.curso;
    this.modelo.seccion = h.seccion;
    this.modelo.modalidad = mod;
    this.modelo.tipoSalon = tipoSalon;
    this.modelo.tipoClase = tipoClase;
    this.modelo.cantidadAlumnos = h.inscritos;
    this.modelo.aforoSalon = h.aforo;

    if (h.carrera && h.carrera.trim()) {
      this.carreraSeleccionada = h.carrera.trim();
    }

    const primeraPerdida = this.opcionesClasePerdida.find(op => this.claveSesion(op.horario) === this.claveSesion(h));
    if (primeraPerdida) {
      this.clasePerdidaClave = primeraPerdida.clave;
      this.fechaOriginal = primeraPerdida.fechaIso;
      this.modelo.fechaOriginal = primeraPerdida.fechaIso;
    }

    const sesionEsVirtual = esAulaVirtual(h.aula) || mod === 'REMOTO';
    this.modelo.esAulaVirtual = sesionEsVirtual;

    if (sesionEsVirtual) {
      this.modelo.aula = esAulaVirtual(h.aula) ? (h.aula ?? '').trim().toUpperCase() : 'AV001';
    } else if (this.modelo.aula && (esAulaVirtual(this.modelo.aula) || !this.esSalonCompatible(this.modelo.aula, tipoSalon, h.inscritos ?? 0))) {
      this.modelo.aula = h.aula && !esAulaVirtual(h.aula) && this.esSalonCompatible(h.aula, tipoSalon, h.inscritos ?? 0) ? h.aula : '';
    } else if (!this.modelo.aula && h.aula) {
      this.modelo.aula = h.aula;
    }

    this.guardarBorrador();
    if (this.modelo.docenteCodigo && this.modelo.curso) {
      this.cargarRecomendaciones();
    }
  }

  onModalidadChange(): void {
    if (this.esModalidadRemota) {
      this.modelo.aula = 'REMOTO';
    } else if ((this.modelo.aula ?? '').trim().toUpperCase() === 'REMOTO' || (this.modelo.aula ?? '').trim().toUpperCase() === 'VIRTUAL') {
      this.modelo.aula = '';
    }
    this.guardarBorrador();
  }

  get salonDetalleActual(): SalonDetalle | null {
    const cod = (this.modelo.aula ?? '').trim().toUpperCase();
    return cod ? this.salonesDetalleMap[cod] ?? null : null;
  }

  get alertaAula(): string {
    if (this.esSesionVirtual) {
      const cod = (this.modelo.aula ?? '').trim().toUpperCase();
      if (cod && !esAulaVirtual(cod)) {
        return `Esta sesión es una Clase Virtual: seleccione un aula virtual (código AV..., ej. AV063, AV254).`;
      }
      return '';
    }
    return validarAulaUtp(this.modelo.aula, false, this.aulasExcelSet);
  }

  get aforoSalonActual(): number | null {
    return this.aforoDeSalon(this.modelo.aula);
  }

  aforoDeSalon(aula?: string | null): number | null {
    const cod = (aula ?? '').trim().toUpperCase();
    return cod && this.aulasAforoMap[cod] !== undefined ? this.aulasAforoMap[cod] : null;
  }

  get alertaCapacidadSalon(): string {
    if (this.esSesionVirtual) {
      return '';
    }
    const aforo = this.aforoSalonActual;
    const inscritos = this.disponibilidadPresencial?.totalEstudiantes ?? this.cursoSeleccionadoInfo?.inscritos ?? 0;
    if (aforo !== null && inscritos > aforo) {
      return `Capacidad excedida en el salón ${(this.modelo.aula ?? '').trim().toUpperCase()}: ${inscritos} alumnos inscritos superan el aforo máximo de ${aforo}.`;
    }
    return '';
  }

  get infoAulaActual(): string {
    const aula = (this.modelo.aula ?? '').trim();
    if (!aula || this.alertaAula) {
      return '';
    }
    return etiquetaUbicacionAula(aula);
  }

  get alertaRangoHorario(): string {
    if (!this.modelo.horaInicio || !this.modelo.horaFin) {
      return '';
    }
    const ini = this.aMinutos(this.modelo.horaInicio);
    const fin = this.aMinutos(this.modelo.horaFin);
    if (fin <= ini) {
      return 'La hora de fin debe ser posterior a la hora de inicio.';
    }
    if (this.diaSeleccionado === 'SUNDAY') {
      if (ini < this.HORA_MIN_MINUTOS || fin > this.HORA_MAX_DOMINGO_MINUTOS) {
        return 'Los domingos el horario universitario permitido es de 07:00 am a 02:00 pm (14:00).';
      }
    } else if (ini < this.HORA_MIN_MINUTOS || fin > this.HORA_MAX_MINUTOS) {
      return 'El horario universitario permitido de lunes a sábado es de 07:00 am a 10:30 pm (22:30).';
    }
    const duracion = fin - ini;
    if (duracion < 45 || duracion % 45 !== 0) {
      return `La duración debe ser múltiplo de la hora académica de 45 minutos (ej. 45 min, 90 min o 135 min). Actual: ${duracion} min.`;
    }
    return '';
  }

  esFranjaPermitidaEnDia(dia: string, franja: FranjaHoraria): boolean {
    if (dia === 'SUNDAY') {
      return this.aMinutos(franja.fin) <= this.HORA_MAX_DOMINGO_MINUTOS;
    }
    return true;
  }

  get alertaIntervaloTraslado(): string {
    if (!this.modelo.docenteCodigo || !this.modelo.fecha || !this.modelo.horaInicio || !this.modelo.horaFin) {
      return '';
    }
    const ini = this.aMinutos(this.modelo.horaInicio);
    const fin = this.aMinutos(this.modelo.horaFin);
    if (fin <= ini) {
      return '';
    }

    const dia = this.diaDeFecha(this.modelo.fecha);
    const docCod = this.modelo.docenteCodigo.trim().toUpperCase();

    const sesionesDocente: Array<{ curso: string; hi: string; hf: string }> = [];

    if (dia) {
      for (const h of this.horariosDocente) {
        if (h.dia === dia) {
          sesionesDocente.push({ curso: h.curso, hi: h.horaInicio, hf: h.horaFin });
        }
      }
    }

    for (const r of this.reprogramacionesCatalogo) {
      if (r.estado !== 'RECHAZADO' && r.docenteCodigo?.toUpperCase() === docCod && r.fecha === this.modelo.fecha) {
        sesionesDocente.push({ curso: `${r.curso} (Recuperación)`, hi: r.horaInicio, hf: r.horaFin });
      }
    }

    for (const s of sesionesDocente) {
      const sIni = this.aMinutos(s.hi);
      const sFin = this.aMinutos(s.hf);
      if (ini < sFin && fin > sIni) {
        return `Cruce directo detectado: el docente ya dicta "${s.curso}" de ${this.hora(s.hi)} a ${this.hora(s.hf)}.`;
      }
    }

    return '';
  }

  get formularioListoParaGuardar(): boolean {
    return Boolean(
      this.modelo.docenteCodigo?.trim() &&
      this.modelo.curso?.trim() &&
      this.modelo.fecha &&
      this.modelo.horaInicio &&
      this.modelo.horaFin &&
      !this.alertaAula &&
      !this.alertaCapacidadSalon &&
      !this.alertaRangoHorario &&
      !this.alertaIntervaloTraslado &&
      this.estado !== 'enviando'
    );
  }

  get puedeVerificarDisponibilidad(): boolean {
    return Boolean(
      this.modelo.docenteCodigo?.trim() &&
      this.modelo.curso?.trim() &&
      this.modelo.fecha &&
      this.modelo.horaInicio &&
      this.modelo.horaFin &&
      !this.alertaRangoHorario &&
      !this.verificandoDisponibilidad
    );
  }

  // ===== OPCIONES DE RECUPERACIÓN (>50% recomendadas + <=50% visibles) =====

  get opcionesFiltradas(): OpcionRecuperacion[] {
    if (this.filtroRecomendacion === 'RECOMENDADAS') {
      return this.opcionesRecuperacion.filter(o => o.recomendada);
    }
    if (this.filtroRecomendacion === 'BAJAS') {
      return this.opcionesRecuperacion.filter(o => !o.recomendada);
    }
    return this.opcionesRecuperacion;
  }

  get totalPaginasOpciones(): number {
    return Math.max(1, Math.ceil(this.opcionesFiltradas.length / this.tamPaginaOpciones));
  }

  get opcionesPaginadas(): OpcionRecuperacion[] {
    const ini = (this.paginaOpciones - 1) * this.tamPaginaOpciones;
    return this.opcionesFiltradas.slice(ini, ini + this.tamPaginaOpciones);
  }

  cambiarFiltroRecomendacion(f: FiltroRecomendacion): void {
    this.filtroRecomendacion = f;
    this.paginaOpciones = 1;
  }

  ngOnDestroy(): void {
    this.subs.unsubscribe();
  }

  private inicializarFlujosReactivos(): void {
    // 1. Cálculo reactivo automático de % de asistencia ante cualquier cambio de docente, curso, fecha u horario
    this.subs.add(
      this.disponibilidadTrigger$
        .pipe(
          debounceTime(260),
          map(() => this.firmaDisponibilidadActual()),
          distinctUntilChanged(),
          switchMap(firma => {
            if (!firma || this.alertaRangoHorario) {
              this.verificandoDisponibilidad = false;
              this.disponibilidadPresencial = null;
              this.errorDisponibilidad = '';
              this.cdr.markForCheck();
              return of(null);
            }
            this.verificandoDisponibilidad = true;
            this.errorDisponibilidad = '';
            this.cdr.markForCheck();
            const payload = this.construirPayload();
            const obs$ =
              payload.codCurso && payload.seccion
                ? this.horarioService.obtenerAsistenciaEstimada({
                    codCurso: payload.codCurso,
                    seccion: payload.seccion,
                    curso: payload.curso,
                    fecha: payload.fecha,
                    horaInicio: payload.horaInicio,
                    horaFin: payload.horaFin
                  })
                : this.horarioService.consultarDisponibilidadPresencial(payload);
            return obs$.pipe(
              catchError(() => {
                this.errorDisponibilidad = 'No se pudo consultar el porcentaje de asistencia.';
                return of(null);
              })
            );
          })
        )
        .subscribe(disp => {
          this.verificandoDisponibilidad = false;
          if (disp) {
            this.disponibilidadPresencial = disp;
          }
          this.cdr.markForCheck();
        })
    );

    // 2. Recomendaciones reactivas de fecha/hora al cambiar docente, curso, código o sección
    this.subs.add(
      this.recomendacionesTrigger$
        .pipe(
          debounceTime(260),
          distinctUntilChanged(),
          switchMap(clave => {
            const [doc, cur, codCurso, seccion] = clave.split('|');
            if (!doc || !cur) {
              this.cargandoRecomendaciones = false;
              return of([] as OpcionRecuperacion[]);
            }
            this.cargandoRecomendaciones = true;
            this.cdr.markForCheck();
            return this.horarioService
              .recomendarOpcionesRecuperacion(doc, cur, codCurso || undefined, seccion || undefined)
              .pipe(catchError(() => of([] as OpcionRecuperacion[])));
          })
        )
        .subscribe(opciones => {
          this.opcionesRecuperacion = opciones;
          this.paginaOpciones = 1;
          this.cargandoRecomendaciones = false;
          this.cdr.markForCheck();
        })
    );

    // 3. Carga reactiva de docente (horarios y carga contractual) mientras el usuario escribe
    this.subs.add(
      this.docenteInput$
        .pipe(debounceTime(260), distinctUntilChanged())
        .subscribe(cod => {
          if (cod && this.docentesMap[cod]) {
            this.modelo.docenteCodigo = cod;
            this.cargarHorariosDocente();
          } else if (!cod) {
            this.horariosDocente = [];
            this.resumenCargaDocente = null;
            this.aplicarSesionOrigen(null);
          }
          this.cdr.markForCheck();
        })
    );
  }

  private firmaDisponibilidadActual(): string {
    const doc = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    const cur = (this.modelo.curso ?? '').trim().toUpperCase();
    const codCurso = (this.modelo.codCurso ?? '').trim().toUpperCase();
    const seccion = (this.modelo.seccion ?? '').trim().toUpperCase();
    const fecha = (this.modelo.fecha ?? '').trim();
    const hi = (this.modelo.horaInicio ?? '').trim().slice(0, 5);
    const hf = (this.modelo.horaFin ?? '').trim().slice(0, 5);
    if (!doc || !cur || !fecha || !hi || !hf) {
      return '';
    }
    return `${doc}|${codCurso}|${cur}|${seccion}|${fecha}|${hi}|${hf}`;
  }

  cargarRecomendaciones(): void {
    const doc = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    const cur = (this.modelo.curso ?? '').trim();
    const cod = (this.modelo.codCurso ?? this.sesionSeleccionada?.codCurso ?? '').trim();
    const sec = (this.modelo.seccion ?? this.sesionSeleccionada?.seccion ?? '').trim();
    if (!doc || !cur) {
      this.opcionesRecuperacion = [];
      return;
    }
    this.recomendacionesTrigger$.next(`${doc}|${cur}|${cod}|${sec}`);
  }

  seleccionarOpcionRecomendada(op: OpcionRecuperacion): void {
    this.fechaCalendarioTabla = op.fecha;
    this.modelo.fecha = op.fecha;
    this.modelo.horaInicio = this.hora(op.horaInicio);
    this.modelo.horaFin = this.hora(op.horaFin);
    this.modelo.aula = op.aulaSugerida;
    this.guardarBorrador();
    this.abrirModalRapido(
      op.dia,
      { inicio: this.hora(op.horaInicio), fin: this.hora(op.horaFin), etiqueta: `${this.hora(op.horaInicio)} – ${this.hora(op.horaFin)}` },
      op.aulaSugerida,
      op.fecha
    );
  }

  onFechaCalendarioTablaChange(): void {
    if (!this.fechaCalendarioTabla) {
      return;
    }
    if (this.fechaCalendarioTabla < this.fechaMinimaHoy) {
      this.fechaCalendarioTabla = this.fechaMinimaHoy;
    }
    this.modelo.fecha = this.fechaCalendarioTabla;
    this.guardarBorrador();
  }

  esFechaPasadaEnTabla(diaClave: string): boolean {
    return this.fechaDeDiaEnTabla(diaClave) < this.fechaMinimaHoy;
  }

  asistenciaEnCelda(diaClave: string, fr: FranjaHoraria): number | null {
    const fechaIso = this.fechaDeDiaEnTabla(diaClave);
    const hi = this.hora(fr.inicio);
    const matchExacto = this.opcionesRecuperacion.find(
      op => op.fecha === fechaIso && this.hora(op.horaInicio) === hi
    );
    if (matchExacto) {
      return matchExacto.porcentajeAsistencia;
    }
    const matchDia = this.opcionesRecuperacion.find(
      op => op.dia === diaClave && this.hora(op.horaInicio) === hi
    );
    return matchDia ? matchDia.porcentajeAsistencia : null;
  }

  cumpleFiltroAsistenciaCelda(pct: number | null): boolean {
    if (this.filtroRecomendacion === 'TODAS') {
      return true;
    }
    if (pct === null) {
      return false;
    }
    return this.filtroRecomendacion === 'RECOMENDADAS' ? pct > 50 : pct <= 50;
  }

  get mejorOpcionRecomendada(): OpcionRecuperacion | null {
    if (!this.opcionesRecuperacion.length) {
      return null;
    }
    const ordenadas = [...this.opcionesRecuperacion].sort((a, b) => {
      const aFeriado = obtenerFeriado(a.fecha) !== null;
      const bFeriado = obtenerFeriado(b.fecha) !== null;
      if (aFeriado !== bFeriado) {
        return aFeriado ? 1 : -1;
      }
      if (a.recomendada !== b.recomendada) {
        return a.recomendada ? -1 : 1;
      }
      return b.porcentajeAsistencia - a.porcentajeAsistencia;
    });
    return ordenadas[0] ?? null;
  }

  feriadoDeDiaEnTabla(diaClave: string): FeriadoPeru | null {
    return obtenerFeriado(this.fechaDeDiaEnTabla(diaClave));
  }

  get feriadosEnSemanaTabla(): Array<{ dia: string; fechaCorta: string; feriado: FeriadoPeru }> {
    const lista: Array<{ dia: string; fechaCorta: string; feriado: FeriadoPeru }> = [];
    for (const d of this.diasSemana) {
      const fer = this.feriadoDeDiaEnTabla(d.clave);
      if (fer) {
        lista.push({ dia: d.nombre, fechaCorta: this.fechaCortaDeDiaEnTabla(d.clave), feriado: fer });
      }
    }
    return lista;
  }

  get proximoFeriadoDesdeHoy(): FeriadoPeru | null {
    return obtenerProximoFeriado(this.fechaMinimaHoy);
  }

  get feriadoModal(): FeriadoPeru | null {
    return obtenerFeriado(this.modalFecha);
  }

  irASemanaDeFecha(fechaIso: string): void {
    if (!fechaIso) return;
    this.fechaCalendarioTabla = fechaIso < this.fechaMinimaHoy ? this.fechaMinimaHoy : fechaIso;
    this.modelo.fecha = this.fechaCalendarioTabla;
    this.guardarBorrador();
  }

  readonly fechaMaximaCiclo = '2026-12-13'; // Fin de Semana 18 del ciclo 2026-II
  modalDetalleRecupAbierto = false;
  filtroDrawerRecup: 'TODAS' | 'PENDIENTE' | 'ACEPTADO' | 'RECHAZADO' = 'TODAS';

  get reprogramacionesDocenteTodas(): Reprogramacion[] {
    const doc = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    if (!doc) return [];
    return this.reprogramacionesCatalogo
      .filter(r => (r.docenteCodigo ?? '').trim().toUpperCase() === doc)
      .sort((a, b) => (b.fecha ?? '').localeCompare(a.fecha ?? ''));
  }

  get reprogramacionesActivasDocente(): Reprogramacion[] {
    return this.reprogramacionesDocenteTodas.filter(r => r.estado !== 'RECHAZADO');
  }

  get reprogramacionesDrawerDocente(): Reprogramacion[] {
    const todas = this.reprogramacionesDocenteTodas;
    if (this.filtroDrawerRecup === 'PENDIENTE') {
      return todas.filter(r => r.estado !== 'CONFIRMADO' && r.estado !== 'RECHAZADO');
    }
    if (this.filtroDrawerRecup === 'ACEPTADO') {
      return todas.filter(r => r.estado === 'CONFIRMADO');
    }
    if (this.filtroDrawerRecup === 'RECHAZADO') {
      return todas.filter(r => r.estado === 'RECHAZADO');
    }
    return todas;
  }

  get conteoRecupPendientes(): number {
    return this.reprogramacionesDocenteTodas.filter(r => r.estado !== 'CONFIRMADO' && r.estado !== 'RECHAZADO').length;
  }

  get conteoRecupAceptadas(): number {
    return this.reprogramacionesDocenteTodas.filter(r => r.estado === 'CONFIRMADO').length;
  }

  get conteoRecupRechazadas(): number {
    return this.reprogramacionesDocenteTodas.filter(r => r.estado === 'RECHAZADO').length;
  }

  horasDeReprogramacion(r: Reprogramacion): number {
    const ini = this.aMinutos(r.horaInicio);
    const fin = this.aMinutos(r.horaFin);
    if (fin <= ini) return 0;
    return Math.round(((fin - ini) / 45) * 10) / 10;
  }

  get semanaActualTabla(): number {
    return this.calcularSemanaAcademicaDeFecha(this.fechaDeDiaEnTabla('MONDAY'));
  }

  get puedeAvanzarSemanaTabla(): boolean {
    return this.fechaDeDiaEnTabla('SUNDAY') < this.fechaMaximaCiclo;
  }

  get rangoSemanaTabla(): string {
    return `Sem. ${this.semanaActualTabla} (${this.fechaCortaDeDiaEnTabla('MONDAY')} – ${this.fechaCortaDeDiaEnTabla('SUNDAY')})`;
  }

  get puedeRetrocederSemanaTabla(): boolean {
    return this.fechaDeDiaEnTabla('MONDAY') > this.fechaMinimaHoy;
  }

  cambiarSemanaTabla(deltaSemanas: number): void {
    const baseStr = this.fechaCalendarioTabla || this.fechaMinimaHoy;
    const [y, m, d] = baseStr.split('-').map(Number);
    if (!y || !m || !d) {
      return;
    }
    const dt = new Date(y, m - 1, d);
    dt.setDate(dt.getDate() + deltaSemanas * 7);
    const yy = dt.getFullYear();
    const mm = String(dt.getMonth() + 1).padStart(2, '0');
    const dd = String(dt.getDate()).padStart(2, '0');
    let nueva = `${yy}-${mm}-${dd}`;
    if (nueva < this.fechaMinimaHoy) nueva = this.fechaMinimaHoy;
    if (nueva > this.fechaMaximaCiclo) nueva = this.fechaMaximaCiclo;
    this.fechaCalendarioTabla = nueva;
    this.modelo.fecha = this.fechaCalendarioTabla;
    this.guardarBorrador();
  }

  private hoyIsoLocal(): string {
    const d = new Date();
    const yy = d.getFullYear();
    const mm = String(d.getMonth() + 1).padStart(2, '0');
    const dd = String(d.getDate()).padStart(2, '0');
    return `${yy}-${mm}-${dd}`;
  }

  fechaDeDiaEnTabla(diaClave: string): string {
    const baseStr = this.fechaCalendarioTabla || this.modelo.fecha || this.proximaFechaParaDia('MONDAY');
    const [y, m, d] = baseStr.split('-').map(Number);
    if (!y || !m || !d) {
      return this.proximaFechaParaDia(diaClave);
    }
    const base = new Date(y, m - 1, d);
    const jsDow = base.getDay(); // 0=Dom..6=Sab
    const diffToMonday = jsDow === 0 ? -6 : 1 - jsDow;
    const lunes = new Date(base);
    lunes.setDate(base.getDate() + diffToMonday);
    const offsets: Record<string, number> = {
      MONDAY: 0, TUESDAY: 1, WEDNESDAY: 2, THURSDAY: 3, FRIDAY: 4, SATURDAY: 5, SUNDAY: 6
    };
    const target = new Date(lunes);
    target.setDate(lunes.getDate() + (offsets[diaClave] ?? 0));
    const yy = target.getFullYear();
    const mm = String(target.getMonth() + 1).padStart(2, '0');
    const dd = String(target.getDate()).padStart(2, '0');
    return `${yy}-${mm}-${dd}`;
  }

  fechaCortaDeDiaEnTabla(diaClave: string): string {
    const iso = this.fechaDeDiaEnTabla(diaClave);
    const [, m, d] = iso.split('-');
    return d && m ? `${d}/${m}` : '';
  }

  get coordinadorDeCarrera(): Coordinador | null {
    const carrera = this.carreraSeleccionada.trim().toLowerCase();
    if (!carrera) return null;
    return this.coordinadoresCatalogo.find(c => c.carrera.trim().toLowerCase() === carrera) ?? null;
  }

  get docenteSeleccionado(): Docente | null {
    const cod = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    return cod ? this.docentesMap[cod] ?? null : null;
  }

  get cursoSeleccionadoInfo(): Horario | null {
    const cur = (this.modelo.curso ?? '').trim().toLowerCase();
    if (!cur) {
      return null;
    }
    return this.horariosCatalogo.find(h => h.curso?.toLowerCase() === cur) ?? null;
  }

  get cursosSugeridos(): Horario[] {
    if (this.esDocenteEnSesion && this.horariosDocente.length) {
      const vistosDoc = new Set<string>();
      return this.horariosDocente.filter(h => {
        if (!h.curso || vistosDoc.has(h.curso)) {
          return false;
        }
        vistosDoc.add(h.curso);
        return true;
      });
    }

    const cod = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    const fuente = cod && this.horariosCatalogo.some(h => h.docenteCodigo?.toUpperCase() === cod)
      ? this.horariosCatalogo.filter(h => h.docenteCodigo?.toUpperCase() === cod)
      : this.horariosCatalogo;

    const vistos = new Set<string>();
    const unicos: Horario[] = [];
    for (const h of fuente) {
      if (h.curso && !vistos.has(h.curso)) {
        vistos.add(h.curso);
        unicos.push(h);
      }
    }
    return unicos;
  }

  get diaSeleccionado(): string | null {
    return this.diaDeFecha(this.modelo.fecha);
  }

  get diaSeleccionadoEs(): string {
    const dia = this.diaSeleccionado;
    return dia ? DIAS_ES[dia] : '—';
  }

  get cargaDelDia(): Horario[] {
    const dia = this.diaSeleccionado;
    return dia ? this.horariosDocente.filter(h => h.dia === dia) : [];
  }

  get filtroEsGeneral(): boolean {
    return this.salonFiltro === 'TODOS';
  }

  get tieneFechaYFranja(): boolean {
    return Boolean(this.modelo.fecha && this.modelo.horaInicio && this.modelo.horaFin);
  }

  get salonesCatalogoFiltrados(): string[] {
    return this.salonesCatalogo.filter(s => perteneceASede(s, this.sedeFiltro));
  }

  get salonesDisponiblesEnFranja(): string[] {
    if (!this.tieneFechaYFranja) {
      return [];
    }
    const ocupados = new Set(this.salonesOcupadosEnFranja.map(o => o.aula));
    return this.salonesCatalogo.filter(s => !ocupados.has(s));
  }

  get salonesOcupadosEnFranja(): OcupacionSalon[] {
    if (!this.tieneFechaYFranja) {
      return [];
    }
    const dia = this.diaDeFecha(this.modelo.fecha);
    if (!dia) {
      return [];
    }
    return this.obtenerOcupaciones(dia, this.modelo.horaInicio, this.modelo.horaFin, this.modelo.fecha);
  }

  salonesPrincipalesDisponibles(dia: string, franja: FranjaHoraria): string[] {
    const ocupados = new Set(this.obtenerOcupaciones(dia, franja.inicio, franja.fin).map(o => o.aula));
    const fuente = this.salonesCatalogo.length ? this.salonesCatalogo : SALONES_PRINCIPALES_UTP;
    const tipoReq = this.tipoSalonRequerido;
    const minInscritos = this.inscritosRequeridos;
    return fuente
      .filter(s => s !== 'A0000' && !s.endsWith('0000'))
      .filter(s => this.esSesionVirtual ? esAulaVirtual(s) : !esAulaVirtual(s))
      .filter(s => this.esSesionVirtual || perteneceASede(s, this.sedeFiltro))
      .filter(s => !ocupados.has(s))
      .filter(s => this.esSesionVirtual || !this.sesionSeleccionada || this.esSalonCompatible(s, tipoReq, minInscritos))
      .slice(0, 15);
  }

  ocupacionesEnCelda(dia: string, franja: FranjaHoraria): OcupacionSalon[] {
    return this.obtenerOcupaciones(dia, franja.inicio, franja.fin)
      .filter(o => perteneceASede(o.aula, this.sedeFiltro));
  }

  ocupacionDeSalonEnCelda(salon: string, dia: string, franja: FranjaHoraria): OcupacionSalon | null {
    const target = salon.toUpperCase();
    return this.obtenerOcupaciones(dia, franja.inicio, franja.fin).find(o => o.aula === target) ?? null;
  }

  onSedeFiltroChange(): void {
    if (this.salonFiltro !== 'TODOS' && !perteneceASede(this.salonFiltro, this.sedeFiltro)) {
      this.salonFiltro = 'TODOS';
    }
    this.guardarBorrador();
  }

  verTodosLosSalones(): void {
    this.sedeFiltro = 'TODAS';
    this.salonFiltro = 'TODOS';
    this.guardarBorrador();
  }

  seleccionarSalon(aula: string): void {
    this.modelo.aula = aula;
    if (this.salonFiltro === 'TODOS') {
      this.salonFiltro = aula;
    }
    this.guardarBorrador();
  }

  seleccionarBloqueDisponible(dia: string, franja: FranjaHoraria, salon: string): void {
    this.abrirModalRapido(dia, franja, salon);
  }

  // ===== LÓGICA DEL MODAL DE RECUPERACIÓN RÁPIDA =====

  get modalDiaEs(): string {
    return DIAS_ES[this.modalDiaClave] ?? this.modalDiaClave;
  }

  get modalEsVirtual(): boolean {
    if (!this.modalSesionSeleccionada) return false;
    return esAulaVirtual(this.modalSesionSeleccionada.aula)
      || normalizarModalidad(this.modalSesionSeleccionada.modalidad) === 'REMOTO';
  }

  get modalTipoSalon(): 'TEORIA' | 'PRACTICA' {
    return this.tipoSalonDeHorario(this.modalSesionSeleccionada);
  }

  get modalInscritos(): number {
    return this.modalSesionSeleccionada?.inscritos ?? 0;
  }

  get salonesModalDisponibles(): string[] {
    if (this.modalEsVirtual) {
      const base = this.modalSalonesBackend && this.modalSalonesBackend.length
        ? this.modalSalonesBackend
        : this.salonesCatalogo.filter(s => s.toUpperCase().startsWith('AV'));
      const origen = (this.modalSesionSeleccionada?.aula ?? '').trim().toUpperCase();
      if (origen && origen.startsWith('AV')) {
        return [origen, ...base.filter(a => a !== origen)].slice(0, 18);
      }
      return base.slice(0, 18);
    }

    const ocupadosLocal = new Set(
      this.obtenerOcupaciones(this.modalDiaClave, this.modalHoraInicio, this.modalHoraFin, this.modalFecha)
        .map(o => o.aula)
    );

    // Mantener coincidencia exacta 1 a 1 con los salones visibles en la celda de la tabla
    if (this.modalSalonesDeTabla && this.modalSalonesDeTabla.length > 0) {
      return this.modalSalonesDeTabla
        .filter(s => s !== 'A0000' && !s.endsWith('0000'))
        .filter(s => !ocupadosLocal.has(s));
    }

    if (this.modalSalonesBackend !== null) {
      const filtradosSede = this.modalSalonesBackend
        .filter(s => s !== 'A0000' && !s.endsWith('0000'))
        .filter(s => !ocupadosLocal.has(s))
        .filter(s => perteneceASede(s, this.sedeFiltro));
      if (filtradosSede.length > 0 || this.sedeFiltro === 'TODAS') {
        return filtradosSede.slice(0, 15);
      }
      return this.modalSalonesBackend
        .filter(s => s !== 'A0000' && !s.endsWith('0000'))
        .filter(s => !ocupadosLocal.has(s))
        .slice(0, 15);
    }

    const tipoReq = this.modalTipoSalon;
    const minInscritos = this.modalInscritos;

    return this.salonesCatalogo
      .filter(s => s !== 'A0000' && !s.endsWith('0000'))
      .filter(s => !esAulaVirtual(s))
      .filter(s => perteneceASede(s, this.sedeFiltro))
      .filter(s => !ocupadosLocal.has(s))
      .filter(s => !this.modalSesionSeleccionada || this.esSalonCompatible(s, tipoReq, minInscritos))
      .slice(0, 15);
  }

  get modalPuedeConfirmar(): boolean {
    return Boolean(
      this.modalDocenteCodigo.trim() &&
      this.modalSesionSeleccionada &&
      this.modalFecha &&
      this.modalHoraInicio &&
      this.modalHoraFin &&
      this.modalSalonSeleccionado &&
      this.modalEstado !== 'enviando'
    );
  }

  abrirModalRapido(dia: string, franja: FranjaHoraria, salonInicial?: string, fechaExplicita?: string): void {
    const fechaObjetivo = fechaExplicita || this.fechaDeDiaEnTabla(dia);
    if (fechaObjetivo < this.fechaMinimaHoy) {
      return;
    }
    this.modalRapidoAbierto = true;
    this.modalDiaClave = dia;
    this.modalFecha = fechaObjetivo;
    this.modalSemanaAcademica = this.calcularSemanaAcademicaDeFecha(this.modalFecha);
    this.modalHoraInicio = franja.inicio;
    this.modalHoraFin = franja.fin;
    this.modalMotivo = this.modelo.motivo || this.motivosCatalogo[0];
    this.modalEstado = 'idle';
    this.modalMensaje = '';
    this.modalConfirmada = null;
    this.modalCodigoSolicitud = '';
    this.modalSalonesDeTabla = this.salonesPrincipalesDisponibles(dia, franja);
    this.modalSalonesBackend = null;
    this.modalAsistencia = null;
    this.modalSalonSeleccionado = salonInicial ? salonInicial.trim().toUpperCase() : '';

    const docActual = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    this.modalDocenteCodigo = docActual;

    if (docActual && this.horariosDocente.length > 0) {
      this.modalHorariosDocente = [...this.horariosDocente];
      const sesionPref = this.sesionSeleccionada ?? this.horariosDocente[0];
      this.seleccionarSesionModal(sesionPref, salonInicial);
    } else if (docActual) {
      this.cargarHorariosModal(salonInicial);
    } else {
      this.modalHorariosDocente = [];
      this.modalSesionSeleccionada = null;
      this.modalSesionClave = '';
      this.asegurarSalonModal(salonInicial);
    }
    this.cdr.markForCheck();
  }

  cerrarModalRapido(): void {
    this.modalRapidoAbierto = false;
    this.cdr.markForCheck();
  }

  onModalSemanaChange(): void {
    this.modalSalonesDeTabla = null;
    this.modalFecha = this.fechaDeSemanaYDia(this.modalSemanaAcademica, this.modalDiaClave);
    this.modalEstado = 'idle';
    this.modalMensaje = '';
    this.asegurarSalonModal(this.modalSalonSeleccionado);
    this.consultarAsistenciaModal();
  }

  onModalFechaChange(): void {
    this.modalSalonesDeTabla = null;
    const nuevoDia = this.diaDeFecha(this.modalFecha);
    if (nuevoDia) {
      this.modalDiaClave = nuevoDia;
    }
    this.modalSemanaAcademica = this.calcularSemanaAcademicaDeFecha(this.modalFecha);
    this.modalEstado = 'idle';
    this.modalMensaje = '';
    this.asegurarSalonModal(this.modalSalonSeleccionado);
    this.consultarAsistenciaModal();
  }

  onModalDocenteChange(): void {
    const cod = (this.modalDocenteCodigo ?? '').trim().toUpperCase();
    this.modalDocenteCodigo = cod;
    this.modalEstado = 'idle';
    this.modalMensaje = '';
    if (cod && this.docentesMap[cod]) {
      this.cargarHorariosModal(this.modalSalonSeleccionado);
    } else if (!cod) {
      this.modalHorariosDocente = [];
      this.modalSesionSeleccionada = null;
      this.modalSesionClave = '';
    }
  }

  cargarHorariosModal(salonPreferido?: string): void {
    const cod = (this.modalDocenteCodigo ?? '').trim().toUpperCase();
    if (!cod) return;
    this.modalCargandoHorarios = true;
    this.horarioService.horariosDocente(cod).pipe(catchError(() => of([] as Horario[]))).subscribe(hs => {
      this.modalCargandoHorarios = false;
      this.modalHorariosDocente = hs;
      this.seleccionarSesionModal(hs.length > 0 ? hs[0] : null, salonPreferido);
      this.cdr.markForCheck();
    });
  }

  onModalSesionChange(clave: string): void {
    this.modalSalonesDeTabla = null;
    const encontrada = this.modalHorariosDocente.find(h => this.claveSesion(h) === clave) ?? null;
    this.seleccionarSesionModal(encontrada, this.modalSalonSeleccionado);
  }

  seleccionarSesionModal(h: Horario | null, salonPreferido?: string): void {
    this.modalSesionSeleccionada = h;
    this.modalSesionClave = h ? this.claveSesion(h) : '';
    this.modalEstado = 'idle';
    this.modalMensaje = '';
    this.asegurarSalonModal(salonPreferido);
    this.consultarAsistenciaModal();
  }

  consultarAsistenciaModal(): void {
    const sel = this.modalSesionSeleccionada;
    if (!this.modalRapidoAbierto || !sel || !this.modalFecha || !this.modalHoraInicio || !this.modalHoraFin) {
      this.modalAsistencia = null;
      return;
    }
    this.modalCargandoAsistencia = true;
    this.horarioService.obtenerAsistenciaEstimada({
      codCurso: sel.codCurso,
      seccion: sel.seccion,
      curso: sel.curso,
      fecha: this.modalFecha,
      horaInicio: this.modalHoraInicio,
      horaFin: this.modalHoraFin
    }).pipe(catchError(() => of(null))).subscribe(res => {
      this.modalCargandoAsistencia = false;
      this.modalAsistencia = res;
      this.cdr.markForCheck();
    });
  }

  private asegurarSalonModal(salonPreferido?: string): void {
    const disponibles = this.salonesModalDisponibles;
    const pref = (salonPreferido ?? '').trim().toUpperCase();
    if (pref && disponibles.includes(pref)) {
      this.modalSalonSeleccionado = pref;
    } else {
      this.modalSalonSeleccionado = disponibles.length > 0 ? disponibles[0] : '';
    }
    this.consultarSalonesLibresModal(salonPreferido);
  }

  private consultarSalonesLibresModal(salonPreferido?: string): void {
    if (!this.modalRapidoAbierto || !this.modalDiaClave || !this.modalHoraInicio || !this.modalHoraFin) {
      return;
    }
    this.modalCargandoSalones = true;
    this.horarioPresencialService.listarAulasLibres({
      dia: this.modalDiaClave,
      horaInicio: this.modalHoraInicio,
      horaFin: this.modalHoraFin,
      inscritos: this.modalInscritos,
      tipoSalon: this.modalEsVirtual ? '' : this.modalTipoSalon,
      virtual: this.modalEsVirtual
    }).pipe(catchError(() => of(null))).subscribe(lista => {
      this.modalCargandoSalones = false;
      if (lista) {
        this.modalSalonesBackend = lista.map(a => a.clase.trim().toUpperCase());
        const disp = this.salonesModalDisponibles;
        const pref = (salonPreferido ?? this.modalSalonSeleccionado ?? '').trim().toUpperCase();
        if (pref && disp.includes(pref)) {
          this.modalSalonSeleccionado = pref;
        } else {
          this.modalSalonSeleccionado = disp.length > 0 ? disp[0] : '';
        }
      }
      this.cdr.markForCheck();
    });
  }

  confirmarModalRapido(): void {
    if (!this.modalPuedeConfirmar || !this.modalSesionSeleccionada) {
      return;
    }
    const sel = this.modalSesionSeleccionada;
    const mod = normalizarModalidad(sel.modalidad);
    const esVirt = this.modalEsVirtual;
    const tipoSalon = this.modalTipoSalon;
    const tipoClase = sel.tipoClase?.trim()
      || (tipoSalon === 'PRACTICA'
        ? (esVirt ? 'Práctica Remoto' : 'Práctica Presencial')
        : (esVirt ? 'Teoría Remoto' : 'Teoría Presencial'));
    const aulaElegida = this.modalSalonSeleccionado.trim().toUpperCase();
    const aforoSalon = esVirt ? undefined : (this.aforoDeSalon(aulaElegida) ?? sel.aforo);

    const payload: Reprogramacion = {
      ...(sel.id != null ? { horarioOrigenId: sel.id } : {}),
      docenteCodigo: this.modalDocenteCodigo.trim().toUpperCase(),
      ...(sel.codCurso ? { codCurso: sel.codCurso } : {}),
      curso: sel.curso,
      ...(sel.seccion ? { seccion: sel.seccion } : {}),
      fecha: this.modalFecha,
      semanaAcademica: this.modalSemanaAcademica,
      horaInicio: this.normalizarHora(this.modalHoraInicio),
      horaFin: this.normalizarHora(this.modalHoraFin),
      modalidad: mod,
      esAulaVirtual: esVirt,
      tipoSalon,
      tipoClase,
      ...(sel.inscritos != null ? { cantidadAlumnos: sel.inscritos } : {}),
      ...(aforoSalon != null ? { aforoSalon } : {}),
      motivo: (this.modalMotivo ?? '').trim() || this.motivosCatalogo[0],
      aula: aulaElegida
    };

    this.modalEstado = 'enviando';
    this.modalMensaje = '';

    this.horarioService.reprogramar(payload).subscribe({
      next: texto => {
        this.modalEstado = 'ok';
        this.modalMensaje = (texto || 'Recuperación registrada sin cruces.') + ' Se envió notificación al Coordinador Académico.';
        this.modalConfirmada = payload;
        this.modalCodigoSolicitud = `#REP-2026-${String(Math.floor(1000 + Math.random() * 8999))}`;
        this.horarioService.setUltimaReprogramacion(payload);
        this.notificacionService.refrescarAhora();
        // Actualización reactiva inmediata de la tabla semanal de fondo y carga del docente
        this.reprogramacionesCatalogo = [...this.reprogramacionesCatalogo, payload];
        this.recargarReprogramaciones();
        if (this.modalDocenteCodigo) {
          this.horarioService.obtenerCargaDocente(this.modalDocenteCodigo).pipe(catchError(() => of(null))).subscribe(rc => {
            this.resumenCargaDocente = rc;
            this.cdr.markForCheck();
          });
        }
        this.cdr.markForCheck();
      },
      error: (err: HttpErrorResponse) => {
        if (err.status === 400) {
          this.modalEstado = 'conflicto';
          this.modalMensaje = typeof err.error === 'string' && err.error
            ? err.error
            : 'Se detectó un cruce de horario del docente o estudiantes.';
        } else {
          this.modalEstado = 'error';
          this.modalMensaje = err.status === 0
            ? 'No se pudo conectar con el servidor.'
            : `Error inesperado del servidor (HTTP ${err.status}).`;
        }
        this.cdr.markForCheck();
      }
    });
  }

  exportarPdfDesdeModal(): void {
    const r = this.modalConfirmada;
    if (!r) return;
    const hoy = new Date();
    const fechaEmision = `${String(hoy.getDate()).padStart(2, '0')}/${String(hoy.getMonth() + 1).padStart(2, '0')}/${hoy.getFullYear()}`;
    const tipo = r.tipoSalon === 'PRACTICA' ? 'CLASE PRÁCTICA' : 'CLASE TEÓRICA';

    this.pdfExportService.exportarConstanciaRecuperacion({
      codigoSolicitud: this.modalCodigoSolicitud || '#REP-2026-RAPIDA',
      estado: 'CONFIRMADO',
      fechaEmision,
      docenteCodigo: r.docenteCodigo,
      docenteNombre: this.nombreDocente(r.docenteCodigo),
      codCurso: r.codCurso,
      curso: r.curso,
      seccion: r.seccion,
      modalidad: etiquetaModalidad(r.modalidad),
      tipoSalon: tipo,
      tipoClase: r.tipoClase,
      aulaAsignada: r.aula || 'Por asignar',
      ubicacionAula: r.aula ? this.ubicacionAula(r.aula) : 'Entorno Virtual UTP',
      cantidadAlumnos: r.cantidadAlumnos ?? null,
      aforoSalon: r.aforoSalon ?? null,
      porcentajeAsistencia: r.porcentajeAsistencia ?? null,
      fechaRecuperacion: this.fechaEs(r.fecha),
      horaInicio: this.hora(r.horaInicio),
      horaFin: this.hora(r.horaFin),
      motivo: r.motivo,
      observacionCoordinador: 'Registrado desde Modal de Recuperación Rápida UTP'
    });
  }

  onDocenteChange(): void {
    if (this.esDocenteEnSesion) {
      return;
    }
    const cod = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    this.docenteInput$.next(cod);
    this.guardarBorrador();
  }

  onCursoChange(): void {
    const cur = (this.modelo.curso ?? '').trim();
    if (!cur) {
      return;
    }
    const encontrado = this.horariosCatalogo.find(h => h.curso?.toLowerCase() === cur.toLowerCase());
    if (encontrado && !(this.modelo.docenteCodigo ?? '').trim()) {
      this.modelo.docenteCodigo = encontrado.docenteCodigo;
      this.cargarHorariosDocente();
    }
    this.disponibilidadPresencial = null;
    this.guardarBorrador();
    if (this.modelo.docenteCodigo && this.modelo.curso) {
      this.cargarRecomendaciones();
    }
  }

  cargarHorariosDocente(preseleccionarCurso = false): void {
    const codigo = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    this.modelo.docenteCodigo = codigo;
    if (!codigo) {
      this.horariosDocente = [];
      this.resumenCargaDocente = null;
      this.sesionSeleccionada = null;
      this.sesionOrigenId = '';
      this.sesionesEnFechaOriginal = [];
      return;
    }
    this.horarioService.obtenerCargaDocente(codigo).pipe(catchError(() => of(null))).subscribe(rc => {
      this.resumenCargaDocente = rc;
      this.cdr.markForCheck();
    });
    this.horarioService.horariosDocente(codigo).subscribe({
      next: hs => {
        this.horariosDocente = hs;
        if (this.preseleccionadoHorario && hs.length > 0) {
          const pre = this.preseleccionadoHorario;
          const exacto = hs.find(h =>
            (pre.id != null && h.id === pre.id) ||
            (h.curso?.toLowerCase() === pre.curso?.toLowerCase() &&
              (h.seccion ?? '') === (pre.seccion ?? '') &&
              h.dia === pre.dia &&
              this.hora(h.horaInicio) === this.hora(pre.horaInicio))
          ) ?? hs.find(h => h.curso?.toLowerCase() === pre.curso?.toLowerCase());
          this.preseleccionadoHorario = null;
          this.aplicarSesionOrigen(exacto ?? hs[0]);
        } else if (this.fechaOriginal) {
          this.onFechaOriginalChange();
        } else if (hs.length > 0) {
          const matchCurso = this.modelo.curso
            ? hs.find(h => h.curso?.toLowerCase() === this.modelo.curso.trim().toLowerCase())
            : null;
          if (matchCurso) {
            this.aplicarSesionOrigen(matchCurso);
          } else if (preseleccionarCurso || !this.sesionSeleccionada) {
            this.aplicarSesionOrigen(hs[0]);
          }
        } else {
          this.aplicarSesionOrigen(null);
        }
        this.cdr.markForCheck();
      },
      error: () => {
        this.horariosDocente = [];
        this.aplicarSesionOrigen(null);
        this.cdr.markForCheck();
      }
    });
  }

  verificarDisponibilidad(): void {
    if (!this.puedeVerificarDisponibilidad) {
      return;
    }
    this.verificandoDisponibilidad = true;
    this.errorDisponibilidad = '';
    this.disponibilidadPresencial = null;

    const payload = this.construirPayload();
    this.horarioService.consultarDisponibilidadPresencial(payload).subscribe({
      next: disp => {
        this.verificandoDisponibilidad = false;
        this.disponibilidadPresencial = disp;
        this.guardarBorrador();
        this.cdr.markForCheck();
      },
      error: () => {
        this.verificandoDisponibilidad = false;
        this.errorDisponibilidad = 'No se pudo consultar el porcentaje de asistencia.';
        this.cdr.markForCheck();
      }
    });
  }

  guardar(form: NgForm): void {
    if (form.invalid || !this.formularioListoParaGuardar) {
      form.control.markAllAsTouched();
      return;
    }

    const payload = this.construirPayload();
    this.estado = 'enviando';
    this.mensaje = '';
    this.guardarBorrador();

    this.horarioService.reprogramar(payload).subscribe({
      next: texto => {
        this.estado = 'ok';
        this.mensaje = texto || 'Reprogramación registrada sin cruces.';
        this.horarioService.setUltimaReprogramacion(payload);
        const doc = this.docenteSeleccionado;
        this.horarioService.setUltimaConfirmacion({
          solicitudNumero: `#REP-2026-${String(Math.floor(1000 + Math.random() * 8999))}`,
          estado: 'SOLICITADO',
          mensaje: this.mensaje,
          docenteNombre: doc ? `${doc.nombres} ${doc.apellidos}` : undefined,
          reprogramacion: payload,
          fechaRegistro: new Date().toISOString(),
          disponibilidadPresencial: this.disponibilidadPresencial
        });
        this.recargarReprogramaciones();
        this.horarioService.obtenerCargaDocente(payload.docenteCodigo).pipe(catchError(() => of(null))).subscribe(rc => {
          this.resumenCargaDocente = rc;
          this.cdr.markForCheck();
        });
        this.disponibilidadTrigger$.next();
        this.cdr.markForCheck();
      },
      error: (err: HttpErrorResponse) => {
        if (err.status === 400) {
          this.estado = 'conflicto';
          this.mensaje = typeof err.error === 'string' && err.error
            ? err.error
            : 'Se detectó un cruce de horario.';
        } else {
          this.estado = 'error';
          this.mensaje = err.status === 0
            ? 'No se pudo conectar con el servidor.'
            : `Error inesperado del servidor (HTTP ${err.status}).`;
        }
        this.cdr.markForCheck();
      }
    });
  }

  limpiar(form: NgForm): void {
    const docenteFijo = this.esDocenteEnSesion ? this.modelo.docenteCodigo : '';
    const primerCurso = this.esDocenteEnSesion && this.cursosSugeridos.length ? this.cursosSugeridos[0].curso : '';
    form.resetForm();
    this.modelo = this.modeloVacio();
    this.modelo.docenteCodigo = docenteFijo;
    this.modelo.curso = primerCurso;
    this.modelo.fecha = this.proximaFechaParaDia('MONDAY');
    this.modelo.horaInicio = '08:45';
    this.modelo.horaFin = '10:15';
    this.disponibilidadPresencial = null;
    this.errorDisponibilidad = '';
    if (!docenteFijo) {
      this.horariosDocente = [];
      this.opcionesRecuperacion = [];
    }
    this.estado = 'idle';
    this.mensaje = '';
    this.horarioService.setBorradorReprogramacion(null);
  }

  regresar(): void {
    this.guardarBorrador();
    if (typeof window !== 'undefined' && window.history.length > 1) {
      this.location.back();
    } else {
      this.router.navigate(['/consulta-horario']);
    }
  }

  irAConfirmacion(): void {
    this.guardarBorrador();
    this.router.navigate(['/confirmacion']);
  }

  guardarBorrador(): void {
    this.horarioService.setBorradorReprogramacion({
      docenteCodigo: this.modelo.docenteCodigo,
      curso: this.modelo.curso,
      fecha: this.modelo.fecha,
      horaInicio: this.modelo.horaInicio,
      horaFin: this.modelo.horaFin,
      aula: this.modelo.aula,
      motivo: this.modelo.motivo,
      sedeFiltro: this.sedeFiltro,
      salonFiltro: this.salonFiltro
    });
    this.disponibilidadTrigger$.next();
    const doc = (this.modelo.docenteCodigo ?? '').trim().toUpperCase();
    const cur = (this.modelo.curso ?? '').trim();
    const cod = (this.modelo.codCurso ?? this.sesionSeleccionada?.codCurso ?? '').trim();
    const sec = (this.modelo.seccion ?? this.sesionSeleccionada?.seccion ?? '').trim();
    if (doc && cur) {
      this.recomendacionesTrigger$.next(`${doc}|${cur}|${cod}|${sec}`);
    }
  }

  ubicacionAula(aula?: string): string {
    return etiquetaUbicacionAula(aula);
  }

  ubicacionAulaCorta(aula?: string): string {
    return etiquetaCortaAula(aula);
  }

  esAulaSubterranea(aula?: string): boolean {
    return obtenerInfoAula(aula).esSubterranea;
  }

  nombreDocente(docenteCodigo: string): string {
    const d = this.docentesMap[docenteCodigo?.trim().toUpperCase()];
    return d ? `${d.nombres} ${d.apellidos}` : 'Docente titular';
  }

  diaEs(dia: string): string {
    return DIAS_ES[dia?.toUpperCase()] ?? dia;
  }

  fechaEs(fecha: string): string {
    const [y, m, d] = (fecha ?? '').split('-');
    return y && m && d ? `${d}/${m}/${y}` : fecha;
  }

  normalizarHora(valor: string): string {
    const v = (valor ?? '').trim();
    return /^\d{2}:\d{2}$/.test(v) ? `${v}:00` : v;
  }

  hora(valor: string): string {
    return (valor ?? '').slice(0, 5);
  }

  private construirPayload(): Reprogramacion {
    const mod = normalizarModalidad(this.modelo.modalidad);
    const esVirt = this.esSesionVirtual;
    const aulaInput = (this.modelo.aula ?? '').trim().toUpperCase();
    const aulaLimpia = esVirt ? (aulaInput || 'AV001') : aulaInput;
    const motivoLimpio = (this.modelo.motivo ?? '').trim() || this.motivosCatalogo[0];
    const tipoSalon = this.modelo.tipoSalon === 'PRACTICA' ? 'PRACTICA' : 'TEORIA';
    const tipoClase =
      tipoSalon === 'PRACTICA'
        ? (esVirt ? 'Práctica Remoto' : 'Práctica Presencial')
        : (esVirt ? 'Teoría Remoto' : 'Teoría Presencial');
    const cantidadAlumnos = this.disponibilidadPresencial?.totalEstudiantes ?? this.cursoSeleccionadoInfo?.inscritos;
    const aforoSalon = esVirt ? undefined : (this.aforoSalonActual ?? this.cursoSeleccionadoInfo?.aforo);

    return {
      ...(this.modelo.horarioOrigenId != null ? { horarioOrigenId: this.modelo.horarioOrigenId } : {}),
      docenteCodigo: this.modelo.docenteCodigo.trim().toUpperCase(),
      ...(this.modelo.codCurso ? { codCurso: this.modelo.codCurso } : {}),
      curso: this.modelo.curso.trim(),
      ...(this.modelo.seccion ? { seccion: this.modelo.seccion } : {}),
      ...(this.fechaOriginal ? { fechaOriginal: this.fechaOriginal } : {}),
      fecha: this.modelo.fecha,
      semanaAcademica: this.calcularSemanaAcademicaDeFecha(this.modelo.fecha),
      horaInicio: this.normalizarHora(this.modelo.horaInicio),
      horaFin: this.normalizarHora(this.modelo.horaFin),
      modalidad: mod,
      esAulaVirtual: esVirt,
      tipoSalon,
      tipoClase: this.modelo.tipoClase || tipoClase,
      ...(cantidadAlumnos !== undefined ? { cantidadAlumnos } : {}),
      ...(aforoSalon !== undefined ? { aforoSalon } : {}),
      motivo: motivoLimpio,
      ...(aulaLimpia ? { aula: aulaLimpia } : {})
    };
  }

  private recargarReprogramaciones(): void {
    this.horarioService.listarTodasReprogramaciones().pipe(catchError(() => of([] as Reprogramacion[])))
      .subscribe(reprogs => {
        this.reprogramacionesCatalogo = reprogs;
        this.cdr.markForCheck();
      });
  }

  private obtenerOcupaciones(dia: string, hi: string, hf: string, fechaExacta?: string): OcupacionSalon[] {
    const a = this.aMinutos(hi);
    const b = this.aMinutos(hf);
    if (b <= a) {
      return [];
    }
    const lista: OcupacionSalon[] = [];
    const vistos = new Set<string>();

    for (const h of this.horariosCatalogo) {
      if (h.dia === dia && h.aula?.trim() && this.solapan(h.horaInicio, h.horaFin, a, b)) {
        const aula = h.aula.trim().toUpperCase();
        const key = `${aula}|${h.curso}|R`;
        if (!vistos.has(key)) {
          vistos.add(key);
          lista.push({ aula, curso: h.curso, docenteCodigo: h.docenteCodigo, origen: 'Regular' });
        }
      }
    }

    for (const r of this.reprogramacionesCatalogo) {
      if (r.estado === 'RECHAZADO') continue;
      const coincideDia = fechaExacta ? r.fecha === fechaExacta : this.diaDeFecha(r.fecha) === dia;
      if (coincideDia && r.aula?.trim() && this.solapan(r.horaInicio, r.horaFin, a, b)) {
        const aula = r.aula.trim().toUpperCase();
        const key = `${aula}|${r.curso}|P`;
        if (!vistos.has(key)) {
          vistos.add(key);
          lista.push({ aula, curso: r.curso, docenteCodigo: r.docenteCodigo, origen: 'Recuperación' });
        }
      }
    }

    return lista.sort((x, y) => x.aula.localeCompare(y.aula));
  }

  private diaDeFecha(fecha?: string): string | null {
    if (!fecha) {
      return null;
    }
    const [y, m, d] = fecha.split('-').map(Number);
    if (!y || !m || !d) {
      return null;
    }
    return DIAS_JS[new Date(y, m - 1, d).getDay()];
  }

  private proximaFechaParaDia(diaObjetivo: string): string {
    const hoy = new Date();
    const targetIdx = DIAS_JS.indexOf(diaObjetivo);
    if (targetIdx < 0) {
      return '';
    }
    const diff = (targetIdx - hoy.getDay() + 7) % 7 || 7;
    const fecha = new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + diff);
    const yyyy = fecha.getFullYear();
    const mm = String(fecha.getMonth() + 1).padStart(2, '0');
    const dd = String(fecha.getDate()).padStart(2, '0');
    return `${yyyy}-${mm}-${dd}`;
  }

  private solapan(hi: string, hf: string, inicioMin: number, finMin: number): boolean {
    const x = this.aMinutos(hi);
    const y = this.aMinutos(hf);
    return x < finMin && inicioMin < y;
  }

  private aMinutos(hhmm: string): number {
    const [h, m] = (hhmm ?? '0:0').split(':').map(Number);
    return (h || 0) * 60 + (m || 0);
  }

  private modeloVacio(): Reprogramacion {
    return {
      docenteCodigo: '',
      curso: '',
      fecha: '',
      horaInicio: '',
      horaFin: '',
      aula: '',
      modalidad: 'PRESENCIAL',
      tipoSalon: 'TEORIA',
      motivo: 'Feriado institucional'
    };
  }
}
