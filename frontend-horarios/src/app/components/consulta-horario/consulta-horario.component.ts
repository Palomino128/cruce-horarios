import { ChangeDetectorRef, Component, Input, OnInit, signal } from '@angular/core';
import { Location } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { HorarioService } from '../../services/horario.service';
import { DocenteService } from '../../services/docente.service';
import { EstudianteService } from '../../services/estudiante.service';
import { CoordinadorService } from '../../services/coordinador.service';
import {
  Coordinador,
  Docente,
  Estudiante,
  Horario,
  MODALIDADES_CATALOGO,
  Reprogramacion,
  ResumenCargaDocente,
  TIPOS_SALON_CATALOGO,
  clasificarTipoSalon,
  etiquetaModalidad,
  normalizarModalidad
} from '../../models';
import {
  ClaveSede,
  esAulaVirtual,
  etiquetaCortaAula,
  etiquetaUbicacionAula,
  obtenerInfoAula,
  ubicacionCortaSinSede
} from '../../utils/sedes-utp.util';
import { FeriadoPeru, listarFeriadosDelAnio, obtenerFeriado } from '../../utils/feriados-peru.util';

interface ClaseAfectadaPorFeriado {
  feriado: FeriadoPeru;
  diaNombre: string;
  horario: Horario;
}

export type TipoConsulta = 'docente' | 'estudiante';
type ModoVisualizacion = 'tabla' | 'calendario';

interface SalonAsignadoItem {
  codigo: string;
  esVirtual: boolean;
  tipoSalon: 'TEORIA' | 'PRACTICA';
  ubicacionCorta: string;
  pisoOrden: number;
  claveSede: Exclude<ClaveSede, 'TODAS'>;
}

interface GrupoSalonesSede {
  clave: Exclude<ClaveSede, 'TODAS'>;
  titulo: string;
  salones: SalonAsignadoItem[];
}

interface Persona {
  codigo: string;
  nombres: string;
  apellidos: string;
}

interface BloqueAcademico {
  inicio: string;
  fin: string;
  etiqueta: string;
}

interface EventoCalendario {
  tipo: 'regular' | 'recuperacion';
  codCurso?: string;
  seccion?: string;
  curso: string;
  aula: string;
  docenteCodigo: string;
  detalle: string;
  semanaAcademica?: number;
}

interface CursoAgrupado {
  clave: string;
  codCurso?: string;
  seccion?: string;
  curso: string;
  docenteCodigo: string;
  inscritos: number;
  aforo: number;
  sesiones: Horario[];
}

const DIAS_ES: Record<string, string> = {
  MONDAY: 'Lunes',
  TUESDAY: 'Martes',
  WEDNESDAY: 'Miércoles',
  THURSDAY: 'Jueves',
  FRIDAY: 'Viernes',
  SATURDAY: 'Sábado',
  SUNDAY: 'Domingo'
};

const DIAS_JS = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
const ORDEN_DIAS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

const BLOQUES_ACADEMICOS: BloqueAcademico[] = [
  { inicio: '07:00', fin: '08:30', etiqueta: '07:00 – 08:30' },
  { inicio: '08:45', fin: '10:15', etiqueta: '08:45 – 10:15' },
  { inicio: '10:30', fin: '12:00', etiqueta: '10:30 – 12:00' },
  { inicio: '12:15', fin: '13:45', etiqueta: '12:15 – 13:45' },
  { inicio: '14:00', fin: '15:30', etiqueta: '14:00 – 15:30' },
  { inicio: '15:45', fin: '17:15', etiqueta: '15:45 – 17:15' },
  { inicio: '17:30', fin: '19:00', etiqueta: '17:30 – 19:00' },
  { inicio: '19:15', fin: '20:45', etiqueta: '19:15 – 20:45' },
  { inicio: '21:00', fin: '22:30', etiqueta: '21:00 – 22:30' }
];

@Component({
  selector: 'app-consulta-horario',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './consulta-horario.component.html',
  styleUrl: './consulta-horario.component.scss'
})
export class ConsultaHorarioComponent implements OnInit {
  @Input() modoFijo?: TipoConsulta;

  readonly bloquesAcademicos = BLOQUES_ACADEMICOS;
  readonly diasCalendario = ORDEN_DIAS.map(clave => ({ clave, nombre: DIAS_ES[clave] }));
  readonly modalidades = MODALIDADES_CATALOGO;
  readonly tiposSalon = TIPOS_SALON_CATALOGO;

  tipo: TipoConsulta = 'docente';
  codigo = 'DOC-101';
  carreraFiltro = '';
  modalidadFiltro = '';
  tipoSalonFiltro = '';
  filtroSedeSalones: ClaveSede = 'TODAS';
  readonly modoVista = signal<ModoVisualizacion>('tabla');
  mostrarSugerencias = false;

  esVistaPropia = false;
  soloEstudiante = false;
  esDocenteLogueado = false;

  coordinadoresCatalogo: Coordinador[] = [];
  docentesCatalogo: Docente[] = [];
  estudiantesCatalogo: Estudiante[] = [];
  docentesMap: Record<string, Docente> = {};

  persona: Persona | null = null;
  resumenCarga: ResumenCargaDocente | null = null;
  horarios: Horario[] = [];
  reprogramaciones: Reprogramacion[] = [];

  paginaHorarios = 1;
  tamPaginaHorarios = 5;

  paginaReprog = 1;
  tamPaginaReprog = 5;

  cargando = false;
  buscado = false;
  error = '';

  constructor(
    private horarioService: HorarioService,
    private docenteService: DocenteService,
    private estudianteService: EstudianteService,
    private coordinadorService: CoordinadorService,
    private route: ActivatedRoute,
    private router: Router,
    private location: Location,
    private cdr: ChangeDetectorRef
  ) { }

  ngOnInit(): void {
    const modoRuta = this.route.snapshot.data['modo'] as TipoConsulta | undefined;
    const modo = this.modoFijo ?? modoRuta;
    const sesion = this.horarioService.getSesionActiva();
    if (sesion?.carrera) {
      this.carreraFiltro = sesion.carrera;
    }
    const consultaPrevia = this.horarioService.getEstadoConsulta();

    if (!modo && !sesion) {
      this.router.navigate(['/login']);
      return;
    }

    if (modo) {
      this.tipo = modo;
      this.codigo = consultaPrevia && consultaPrevia.tipo === modo
        ? consultaPrevia.codigo
        : (modo === 'docente' ? 'DOC-101' : 'U23231304');
      this.buscar();
    } else if (sesion) {
      if (sesion.rol === 'Estudiante') {
        this.esVistaPropia = true;
        this.soloEstudiante = true;
        this.tipo = 'estudiante';
        this.codigo = sesion.codigo;
        this.buscar();
      } else if (sesion.rol === 'Docente') {
        this.esVistaPropia = true;
        this.esDocenteLogueado = true;
        this.tipo = 'docente';
        this.codigo = sesion.codigo;
        this.buscar();
      } else {
        this.esVistaPropia = false;
        this.tipo = consultaPrevia?.tipo ?? 'docente';
        this.codigo = consultaPrevia?.codigo ?? 'DOC-101';
        this.buscar();
      }
    }

    this.cargarCatalogos();
  }

  get placeholder(): string {
    return this.tipo === 'docente' ? 'Código o apellido (ej. DOC-101)' : 'Código o apellido (ej. U23231304)';
  }

  get sugerenciasBusqueda(): Persona[] {
    const q = (this.codigo || '').trim().toLowerCase();
    const lista: Persona[] = this.tipo === 'docente' ? this.docentesCatalogo : this.estudiantesCatalogo;
    if (!q) {
      return lista.slice(0, 10);
    }
    const res: Persona[] = [];
    for (const p of lista) {
      if (`${p.codigo} ${p.nombres} ${p.apellidos}`.toLowerCase().includes(q)) {
        res.push(p);
        if (res.length >= 12) break;
      }
    }
    return res;
  }

  get cargaSemanalHoras(): number {
    const minutos = this.horarios.reduce(
      (acc, h) => acc + Math.max(0, this.aMinutos(h.horaFin) - this.aMinutos(h.horaInicio)),
      0
    );
    return Math.round((minutos / 60) * 10) / 10;
  }

  get horasAcademicasSemanales(): number {
    const minutos = this.horarios.reduce(
      (acc, h) => acc + Math.max(0, this.aMinutos(h.horaFin) - this.aMinutos(h.horaInicio)),
      0
    );
    return Math.round(minutos / 45);
  }

  get diasConClase(): number {
    return new Set(this.horarios.map(h => h.dia)).size;
  }

  get salonesAsignados(): string[] {
    const unicos = new Set<string>();
    for (const h of this.horarios) {
      if (h.aula?.trim()) {
        unicos.add(h.aula.trim().toUpperCase());
      }
    }
    for (const r of this.reprogramaciones) {
      if (r.estado !== 'RECHAZADO' && r.aula?.trim()) {
        unicos.add(r.aula.trim().toUpperCase());
      }
    }
    return [...unicos];
  }

  get salonesResumen(): string {
    if (!this.salonesAsignados.length) {
      return 'Sin asignar';
    }
    const grupos = this.salonesAgrupadosPorSede;
    return grupos.map(g => `${g.titulo.replace('SEDE ', '').replace('ENTORNO ', '')}: ${g.salones.length}`).join(' · ');
  }

  get salonesAgrupadosPorSede(): GrupoSalonesSede[] {
    const mapa = new Map<string, SalonAsignadoItem>();

    const registrar = (aulaRaw?: string | null, tipo?: 'TEORIA' | 'PRACTICA') => {
      const codigo = (aulaRaw ?? '').trim().toUpperCase();
      if (!codigo) return;
      const info = obtenerInfoAula(codigo);
      const claveSede: Exclude<ClaveSede, 'TODAS'> = info.claveSede ?? 'PARRA_2';
      const existente = mapa.get(codigo);
      if (existente) {
        if (tipo === 'PRACTICA') {
          existente.tipoSalon = 'PRACTICA';
        }
        return;
      }
      mapa.set(codigo, {
        codigo,
        esVirtual: info.esVirtual,
        tipoSalon: tipo ?? 'TEORIA',
        ubicacionCorta: ubicacionCortaSinSede(codigo),
        pisoOrden: info.pisoOrden,
        claveSede
      });
    };

    for (const h of this.horarios) {
      registrar(h.aula, this.tipoSalonClave(h));
    }
    for (const r of this.reprogramaciones) {
      if (r.estado !== 'RECHAZADO') {
        const t = r.tipoSalon === 'PRACTICA' || clasificarTipoSalon(r.tipoClase) === 'PRACTICA' ? 'PRACTICA' : 'TEORIA';
        registrar(r.aula, t);
      }
    }

    const ordenSedes: Array<{ clave: Exclude<ClaveSede, 'TODAS'>; titulo: string }> = [
      { clave: 'TACNA_ARICA', titulo: 'SEDE TACNA Y ARICA' },
      { clave: 'PARRA_1', titulo: 'SEDE PARRA 1' },
      { clave: 'PARRA_2', titulo: 'SEDE PARRA 2' },
      { clave: 'VIRTUAL', titulo: 'ENTORNO VIRTUAL UTP' }
    ];

    const todos = [...mapa.values()];
    const resultado: GrupoSalonesSede[] = [];

    for (const sede of ordenSedes) {
      const lista = todos
        .filter(s => s.claveSede === sede.clave)
        .sort((a, b) => a.pisoOrden - b.pisoOrden || a.codigo.localeCompare(b.codigo));
      if (lista.length > 0) {
        resultado.push({ clave: sede.clave, titulo: sede.titulo, salones: lista });
      }
    }
    return resultado;
  }

  filtroEntornoSalones: 'TODOS' | 'PRESENCIAL' | 'VIRTUAL' = 'TODOS';

  get salonesAgrupadosFiltrados(): GrupoSalonesSede[] {
    if (this.filtroEntornoSalones === 'TODOS') {
      return this.salonesAgrupadosPorSede;
    }
    if (this.filtroEntornoSalones === 'VIRTUAL') {
      return this.salonesAgrupadosPorSede.filter(g => g.clave === 'VIRTUAL');
    }
    return this.salonesAgrupadosPorSede.filter(g => g.clave !== 'VIRTUAL');
  }

  contarSalonesPorEntorno(entorno: 'TODOS' | 'PRESENCIAL' | 'VIRTUAL'): number {
    if (entorno === 'TODOS') return this.salonesAsignados.length;
    if (entorno === 'VIRTUAL') {
      return this.salonesAgrupadosPorSede.find(g => g.clave === 'VIRTUAL')?.salones.length ?? 0;
    }
    return this.salonesAgrupadosPorSede
      .filter(g => g.clave !== 'VIRTUAL')
      .reduce((acc, g) => acc + g.salones.length, 0);
  }

  contarSalonesPorSede(clave: ClaveSede): number {
    if (clave === 'TODAS') return this.salonesAsignados.length;
    return this.salonesAgrupadosPorSede.find(g => g.clave === clave)?.salones.length ?? 0;
  }

  esVirtual(aula?: string | null): boolean {
    return esAulaVirtual(aula);
  }

  etiquetaAulaSede(aula?: string): string {
    return etiquetaUbicacionAula(aula);
  }

  etiquetaAulaCorta(aula?: string): string {
    return etiquetaCortaAula(aula);
  }

  esAulaSubterranea(aula?: string): boolean {
    return obtenerInfoAula(aula).esSubterranea;
  }

  get horariosFiltrados(): Horario[] {
    return this.horarios.filter(h => {
      if (this.modalidadFiltro && normalizarModalidad(h.modalidad) !== this.modalidadFiltro) {
        return false;
      }
      if (this.tipoSalonFiltro && this.tipoSalonClave(h) !== this.tipoSalonFiltro) {
        return false;
      }
      return true;
    });
  }

  get cursosAgrupados(): CursoAgrupado[] {
    const mapa = new Map<string, CursoAgrupado>();
    for (const h of this.horariosFiltrados) {
      const cod = (h.codCurso ?? '').trim().toUpperCase();
      const sec = (h.seccion ?? '').trim().toUpperCase();
      const doc = (h.docenteCodigo ?? '').trim().toUpperCase();
      const clave = `${cod || (h.curso ?? '').trim().toUpperCase()}|${sec}|${doc}`;
      let grupo = mapa.get(clave);
      if (!grupo) {
        grupo = {
          clave,
          codCurso: h.codCurso?.trim() || undefined,
          seccion: h.seccion?.trim() || undefined,
          curso: h.curso,
          docenteCodigo: h.docenteCodigo,
          inscritos: h.inscritos ?? 0,
          aforo: h.aforo ?? 40,
          sesiones: []
        };
        mapa.set(clave, grupo);
      }
      grupo.sesiones.push(h);
      if ((h.inscritos ?? 0) > grupo.inscritos) {
        grupo.inscritos = h.inscritos ?? 0;
      }
      if ((h.aforo ?? 0) > grupo.aforo) {
        grupo.aforo = h.aforo ?? 40;
      }
    }
    return Array.from(mapa.values());
  }

  get totalPaginasHorarios(): number {
    return Math.max(1, Math.ceil(this.cursosAgrupados.length / this.tamPaginaHorarios));
  }

  get horariosPaginados(): Horario[] {
    const ini = (this.paginaHorarios - 1) * this.tamPaginaHorarios;
    return this.horariosFiltrados.slice(ini, ini + this.tamPaginaHorarios);
  }

  get cursosAgrupadosPaginados(): CursoAgrupado[] {
    const ini = (this.paginaHorarios - 1) * this.tamPaginaHorarios;
    return this.cursosAgrupados.slice(ini, ini + this.tamPaginaHorarios);
  }

  porcentajeOcupacionGrupo(g: CursoAgrupado): number {
    return g.aforo > 0 ? Math.min(100, Math.round((g.inscritos * 100) / g.aforo)) : 0;
  }

  cuposLibresGrupo(g: CursoAgrupado): number {
    return Math.max(0, g.aforo - g.inscritos);
  }

  modalidadClave(h: Horario): string {
    return normalizarModalidad(h.modalidad);
  }

  modalidadEtiqueta(modalidad?: string | null): string {
    return etiquetaModalidad(modalidad);
  }

  tipoSalonClave(h: Horario): 'TEORIA' | 'PRACTICA' {
    if (h.tipoSalon === 'PRACTICA') return 'PRACTICA';
    if (h.tipoSalon === 'TEORIA') return 'TEORIA';
    return clasificarTipoSalon(h.tipoClase);
  }

  porcentajeOcupacion(h: Horario): number {
    const aforo = h.aforo ?? 40;
    const inscritos = h.inscritos ?? 0;
    return aforo > 0 ? Math.min(100, Math.round((inscritos * 100) / aforo)) : 0;
  }

  cuposLibres(h: Horario): number {
    const aforo = h.aforo ?? 40;
    const inscritos = h.inscritos ?? 0;
    return Math.max(0, aforo - inscritos);
  }

  cambiarVista(modo: ModoVisualizacion): void {
    this.modoVista.set(modo);
    this.cdr.detectChanges();
    if (typeof document !== 'undefined') {
      const panel = document.getElementById('vistaHorarioPanel');
      if (panel) {
        panel.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
      }
    }
  }

  cambiarTamPaginaHorarios(tam: number): void {
    this.tamPaginaHorarios = Number(tam) || 5;
    this.paginaHorarios = 1;
    this.cdr.markForCheck();
  }

  cambiarPaginaHorarios(delta: number): void {
    const next = this.paginaHorarios + delta;
    if (next >= 1 && next <= this.totalPaginasHorarios) {
      this.paginaHorarios = next;
      this.cdr.markForCheck();
    }
  }

  get totalPaginasReprog(): number {
    return Math.max(1, Math.ceil(this.reprogramaciones.length / this.tamPaginaReprog));
  }

  get reprogramacionesPaginadas(): Reprogramacion[] {
    const ini = (this.paginaReprog - 1) * this.tamPaginaReprog;
    return this.reprogramaciones.slice(ini, ini + this.tamPaginaReprog);
  }

  cambiarPaginaReprog(delta: number): void {
    const next = this.paginaReprog + delta;
    if (next >= 1 && next <= this.totalPaginasReprog) {
      this.paginaReprog = next;
      this.cdr.markForCheck();
    }
  }

  get puedeContinuarAReprogramacion(): boolean {
    return !this.soloEstudiante && !this.cargando && this.persona !== null;
  }

  esBloqueCerrado(diaClave: string, bloque: BloqueAcademico): boolean {
    return diaClave === 'SUNDAY' && this.aMinutos(bloque.fin) > 14 * 60;
  }

  codigoCursoDe(curso?: string, codExplicito?: string): string {
    const exp = (codExplicito ?? '').trim();
    if (exp) return exp;
    const curNorm = (curso ?? '').trim().toLowerCase();
    if (!curNorm) return '';
    const match = this.horarios.find(h => (h.curso ?? '').trim().toLowerCase() === curNorm && h.codCurso?.trim());
    return match?.codCurso?.trim() ?? '';
  }

  readonly fechaMinimaHoyCalendario = (() => {
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  })();
  fechaBaseCalendario = this.fechaMinimaHoyCalendario;

  fechaDeDiaCalendario(diaClave: string): string {
    const [y, m, d] = this.fechaBaseCalendario.split('-').map(Number);
    const base = new Date(y, m - 1, d);
    const jsDow = base.getDay();
    const diffToMonday = jsDow === 0 ? -6 : 1 - jsDow;
    const lunes = new Date(base);
    lunes.setDate(base.getDate() + diffToMonday);
    const offsets: Record<string, number> = {
      MONDAY: 0, TUESDAY: 1, WEDNESDAY: 2, THURSDAY: 3, FRIDAY: 4, SATURDAY: 5, SUNDAY: 6
    };
    const target = new Date(lunes);
    target.setDate(lunes.getDate() + (offsets[diaClave] ?? 0));
    return `${target.getFullYear()}-${String(target.getMonth() + 1).padStart(2, '0')}-${String(target.getDate()).padStart(2, '0')}`;
  }

  fechaCortaCalendario(diaClave: string): string {
    const [, m, d] = this.fechaDeDiaCalendario(diaClave).split('-');
    return `${d}/${m}`;
  }

  feriadoCalendario(diaClave: string): FeriadoPeru | null {
    return obtenerFeriado(this.fechaDeDiaCalendario(diaClave));
  }

  readonly fechaMaximaCicloCalendario = '2026-12-13'; // Fin de Semana 18
  mostrarDetalleRecup = false;
  filtroDrawerRecup: 'TODAS' | 'PENDIENTE' | 'ACEPTADO' | 'RECHAZADO' = 'TODAS';

  get reprogramacionesActivasLista(): Reprogramacion[] {
    return this.reprogramaciones
      .filter(r => r.estado !== 'RECHAZADO')
      .sort((a, b) => (a.fecha ?? '').localeCompare(b.fecha ?? ''));
  }

  get reprogramacionesDrawerFiltradas(): Reprogramacion[] {
    const todas = [...this.reprogramaciones].sort((a, b) => (b.fecha ?? '').localeCompare(a.fecha ?? ''));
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
    return this.reprogramaciones.filter(r => r.estado !== 'CONFIRMADO' && r.estado !== 'RECHAZADO').length;
  }

  get conteoRecupAceptadas(): number {
    return this.reprogramaciones.filter(r => r.estado === 'CONFIRMADO').length;
  }

  get conteoRecupRechazadas(): number {
    return this.reprogramaciones.filter(r => r.estado === 'RECHAZADO').length;
  }

  horasDeReprogramacion(r: Reprogramacion): number {
    const ini = this.aMinutos(r.horaInicio);
    const fin = this.aMinutos(r.horaFin);
    if (fin <= ini) return 0;
    return Math.round(((fin - ini) / 45) * 10) / 10;
  }

  get semanaActualCalendario(): number {
    return this.calcularSemanaDeFecha(this.fechaDeDiaCalendario('MONDAY'));
  }

  get puedeAvanzarSemanaCalendario(): boolean {
    return this.fechaDeDiaCalendario('SUNDAY') < this.fechaMaximaCicloCalendario;
  }

  get rangoSemanaCalendario(): string {
    return `Sem. ${this.semanaActualCalendario} (${this.fechaCortaCalendario('MONDAY')} – ${this.fechaCortaCalendario('SUNDAY')})`;
  }

  get puedeRetrocederSemanaCalendario(): boolean {
    return this.fechaDeDiaCalendario('MONDAY') > this.fechaMinimaHoyCalendario;
  }

  cambiarSemanaCalendario(deltaSemanas: number): void {
    const [y, m, d] = this.fechaBaseCalendario.split('-').map(Number);
    const dt = new Date(y, m - 1, d);
    dt.setDate(dt.getDate() + deltaSemanas * 7);
    let nueva = `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}-${String(dt.getDate()).padStart(2, '0')}`;
    if (nueva < this.fechaMinimaHoyCalendario) nueva = this.fechaMinimaHoyCalendario;
    if (nueva > this.fechaMaximaCicloCalendario) nueva = this.fechaMaximaCicloCalendario;
    this.fechaBaseCalendario = nueva;
    this.cdr.markForCheck();
  }

  get clasesAfectadasPorFeriados(): ClaseAfectadaPorFeriado[] {
    if (!this.horarios.length) {
      return [];
    }
    const hoy = this.fechaMinimaHoyCalendario;
    const anio = Number(hoy.slice(0, 4)) || new Date().getFullYear();
    const limiteDt = new Date();
    limiteDt.setDate(limiteDt.getDate() + 45);
    const limiteIso = `${limiteDt.getFullYear()}-${String(limiteDt.getMonth() + 1).padStart(2, '0')}-${String(limiteDt.getDate()).padStart(2, '0')}`;

    const feriadosProximos = [...listarFeriadosDelAnio(anio), ...listarFeriadosDelAnio(anio + 1)]
      .filter(f => f.fechaIso >= hoy && f.fechaIso <= limiteIso);

    const resultado: ClaseAfectadaPorFeriado[] = [];
    for (const fer of feriadosProximos) {
      const diaFer = this.diaDeFecha(fer.fechaIso);
      if (!diaFer) continue;
      for (const h of this.horarios) {
        if (h.dia === diaFer) {
          resultado.push({
            feriado: fer,
            diaNombre: this.diaEs(diaFer),
            horario: h
          });
        }
      }
    }
    return resultado;
  }

  proximoFeriadoDeSesion(h: Horario): FeriadoPeru | null {
    const match = this.clasesAfectadasPorFeriados.find(c => c.horario === h);
    return match ? match.feriado : null;
  }

  irAHoyCalendario(): void {
    this.fechaBaseCalendario = this.fechaMinimaHoyCalendario;
    this.cdr.markForCheck();
  }

  eventosEnCelda(diaClave: string, bloque: BloqueAcademico): EventoCalendario[] {
    const iniB = this.aMinutos(bloque.inicio);
    const finB = this.aMinutos(bloque.fin);
    const fechaCelda = this.fechaDeDiaCalendario(diaClave);
    const eventos: EventoCalendario[] = [];

    for (const h of this.horarios) {
      if (h.dia === diaClave && this.solapan(h.horaInicio, h.horaFin, iniB, finB)) {
        eventos.push({
          tipo: 'regular',
          codCurso: h.codCurso,
          seccion: h.seccion,
          curso: h.curso,
          aula: h.aula || 'Por asignar',
          docenteCodigo: h.docenteCodigo,
          detalle: `${this.hora(h.horaInicio)}–${this.hora(h.horaFin)}`
        });
      }
    }

    for (const r of this.reprogramaciones) {
      if (r.estado === 'RECHAZADO') continue;
      if (r.fecha === fechaCelda && this.solapan(r.horaInicio, r.horaFin, iniB, finB)) {
        eventos.push({
          tipo: 'recuperacion',
          codCurso: this.codigoCursoDe(r.curso, r.codCurso),
          seccion: r.seccion,
          curso: r.curso,
          aula: r.aula || 'Por asignar',
          docenteCodigo: r.docenteCodigo,
          detalle: `${this.fechaEs(r.fecha)} · ${this.hora(r.horaInicio)}–${this.hora(r.horaFin)}`,
          semanaAcademica: r.semanaAcademica ?? this.calcularSemanaDeFecha(r.fecha)
        });
      }
    }

    return eventos;
  }

  calcularSemanaDeFecha(fecha?: string): number {
    if (!fecha) return 1;
    const [y, m, d] = fecha.split('-').map(Number);
    if (!y || !m || !d) return 1;
    const inicio = new Date(2026, 7, 10); // 10 Ago 2026 (Semana 1 -> 02/12/2026 = Semana 17, fin Semana 18 = 13/12/2026)
    const target = new Date(y, m - 1, d);
    const diffDias = Math.floor((target.getTime() - inicio.getTime()) / (1000 * 60 * 60 * 24));
    const sem = Math.floor(diffDias / 7) + 1;
    return Math.max(1, Math.min(18, sem));
  }

  porcentajeCargaContractual(): number {
    if (!this.resumenCarga || this.resumenCarga.horasMaximas <= 0) return 0;
    return Math.min(100, Math.round((this.resumenCarga.cargaTotal * 100) / this.resumenCarga.horasMaximas));
  }

  cambiarTipo(tipo: TipoConsulta): void {
    if (this.soloEstudiante && tipo !== 'estudiante') {
      return;
    }
    if (this.tipo === tipo) {
      return;
    }
    this.tipo = tipo;
    this.codigo = tipo === 'docente' ? 'DOC-101' : 'U23231304';
    this.mostrarSugerencias = false;
    this.limpiarResultados();
  }

  seleccionarSugerencia(p: Persona): void {
    this.codigo = p.codigo;
    this.mostrarSugerencias = false;
    this.buscar();
  }

  limpiarBusqueda(): void {
    this.codigo = '';
    this.mostrarSugerencias = false;
    this.limpiarResultados();
  }

  buscar(): void {
    const codigo = this.codigo.trim().toUpperCase();
    if (!codigo) {
      this.error = 'Ingrese un código institucional para realizar la búsqueda.';
      return;
    }
    this.codigo = codigo;
    this.mostrarSugerencias = false;
    this.horarioService.setEstadoConsulta({ tipo: this.tipo, codigo });
    this.limpiarResultados();
    this.cargando = true;

    const persona$ = this.tipo === 'docente'
      ? this.docenteService.buscarPorCodigo(codigo).pipe(catchError(() => of(null)))
      : this.estudianteService.buscarPorCodigo(codigo).pipe(catchError(() => of(null)));

    const horarios$ = (this.tipo === 'docente'
      ? this.horarioService.horariosDocente(codigo)
      : this.horarioService.horariosEstudiante(codigo)
    ).pipe(catchError(() => of([] as Horario[])));

    const reprogramaciones$ = (this.tipo === 'docente'
      ? this.horarioService.reprogramacionesDocente(codigo)
      : this.horarioService.reprogramacionesEstudiante(codigo)
    ).pipe(catchError(() => of([] as Reprogramacion[])));

    const carga$ = this.tipo === 'docente'
      ? this.horarioService.obtenerCargaDocente(codigo).pipe(catchError(() => of(null)))
      : of(null);

    forkJoin({ persona: persona$, horarios: horarios$, reprogramaciones: reprogramaciones$, carga: carga$ }).subscribe({
      next: ({ persona, horarios, reprogramaciones, carga }) => {
        this.cargando = false;
        this.buscado = true;
        if (!persona) {
          this.error = `No se encontró ${this.tipo === 'docente' ? 'el docente' : 'el estudiante'} con código ${codigo}.`;
          this.cdr.markForCheck();
          return;
        }
        this.persona = persona;
        this.resumenCarga = carga;
        this.horarios = [...horarios].sort(
          (a, b) =>
            ORDEN_DIAS.indexOf(a.dia) - ORDEN_DIAS.indexOf(b.dia) ||
            this.aMinutos(a.horaInicio) - this.aMinutos(b.horaInicio)
        );
        this.reprogramaciones = reprogramaciones;
        this.paginaHorarios = 1;
        this.paginaReprog = 1;
        this.cdr.markForCheck();
      },
      error: () => {
        this.cargando = false;
        this.buscado = true;
        this.error = 'No se pudo conectar con el servidor.';
        this.cdr.markForCheck();
      }
    });
  }

  irARecuperarCurso(h: Horario): void {
    this.horarioService.setCursoPreseleccionado({
      docenteCodigo: h.docenteCodigo,
      curso: h.curso,
      horario: h
    });
    this.router.navigate(['/registro-reprogramacion']);
  }

  continuarAReprogramacion(): void {
    if (this.tipo === 'docente' && this.persona) {
      const primerCurso = this.horarios.length ? this.horarios[0].curso : '';
      this.horarioService.setCursoPreseleccionado({
        docenteCodigo: this.persona.codigo,
        curso: primerCurso
      });
    }
    this.router.navigate(['/registro-reprogramacion']);
  }

  regresar(): void {
    if (typeof window !== 'undefined' && window.history.length > 1) {
      this.location.back();
    } else {
      this.router.navigate(['/login']);
    }
  }

  cerrarSesion(): void {
    this.horarioService.cerrarSesion();
    this.router.navigate(['/login']);
  }

  nombreDocente(docenteCodigo: string): string {
    const d = this.docentesMap[docenteCodigo?.trim().toUpperCase()];
    return d ? `${d.nombres} ${d.apellidos}` : 'Docente asignado';
  }

  diaEs(dia: string): string {
    return DIAS_ES[dia?.toUpperCase()] ?? dia;
  }

  hora(valor: string): string {
    return (valor ?? '').slice(0, 5);
  }

  fechaEs(fecha: string): string {
    const [y, m, d] = (fecha ?? '').split('-');
    return y && m && d ? `${d}/${m}/${y}` : fecha;
  }

  etiquetaEstadoReprog(estado?: string): string {
    if (estado === 'CONFIRMADO') return 'Confirmado';
    if (estado === 'RECHAZADO') return 'Rechazado';
    return 'Solicitado';
  }

  private diaDeFecha(fecha?: string): string | null {
    if (!fecha) return null;
    const [y, m, d] = fecha.split('-').map(Number);
    if (!y || !m || !d) return null;
    return DIAS_JS[new Date(y, m - 1, d).getDay()];
  }

  private solapan(hi: string, hf: string, inicioMin: number, finMin: number): boolean {
    const x = this.aMinutos(hi);
    const y = this.aMinutos(hf);
    return x < finMin && inicioMin < y;
  }

  get coordinadorSeleccionado(): Coordinador | null {
    if (!this.carreraFiltro) return null;
    const target = this.carreraFiltro.trim().toLowerCase();
    return this.coordinadoresCatalogo.find(c => c.carrera.trim().toLowerCase() === target) ?? null;
  }

  private cargarCatalogos(): void {
    forkJoin({
      docentes: this.docenteService.listar().pipe(catchError(() => of([] as Docente[]))),
      estudiantes: this.estudianteService.listar().pipe(catchError(() => of([] as Estudiante[]))),
      coordinadores: this.coordinadorService.listarCoordinadores().pipe(catchError(() => of([] as Coordinador[])))
    }).subscribe(({ docentes, estudiantes, coordinadores }) => {
      this.coordinadoresCatalogo = coordinadores;
      this.docentesCatalogo = docentes.filter(d => !d.codigo.toUpperCase().startsWith('COORD'));
      this.estudiantesCatalogo = estudiantes;
      const mapa: Record<string, Docente> = {};
      for (const d of this.docentesCatalogo) {
        if (d.codigo) {
          mapa[d.codigo.toUpperCase()] = d;
        }
      }
      this.docentesMap = mapa;
      this.cdr.markForCheck();
    });
  }

  private limpiarResultados(): void {
    this.persona = null;
    this.resumenCarga = null;
    this.horarios = [];
    this.reprogramaciones = [];
    this.paginaHorarios = 1;
    this.paginaReprog = 1;
    this.error = '';
    this.buscado = false;
  }

  private aMinutos(hhmm: string): number {
    const [h, m] = (hhmm ?? '0:0').split(':').map(Number);
    return (h || 0) * 60 + (m || 0);
  }
}
