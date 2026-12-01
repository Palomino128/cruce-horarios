import { ChangeDetectorRef, Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { HorarioService } from '../../services/horario.service';

@Component({
  selector: 'app-acceso-registro',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './acceso-registro.component.html',
  styleUrl: './acceso-registro.component.scss'
})
export class AccesoRegistroComponent {
  codigo = '';
  password = '';
  mostrarPassword = false;
  cargando = false;
  error = '';

  constructor(
    private horarioService: HorarioService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  get formularioValido(): boolean {
    return Boolean(this.codigo.trim() && this.password.trim()) && !this.cargando;
  }

  togglePassword(): void {
    this.mostrarPassword = !this.mostrarPassword;
  }

  limpiarFormulario(): void {
    this.codigo = '';
    this.password = '';
    this.error = '';
  }

  iniciarSesion(): void {
    this.error = '';
    const cod = (this.codigo ?? '').trim().toUpperCase();
    if (!cod) {
      this.error = 'Ingrese su código institucional.';
      return;
    }
    if (!this.password || !this.password.trim()) {
      this.error = 'Ingrese su contraseña institucional.';
      return;
    }

    this.codigo = cod;
    this.cargando = true;

    this.horarioService.loginUnificado(cod, this.password).subscribe({
      next: sesion => {
        this.cargando = false;
        this.horarioService.setSesionActiva(sesion);
        this.cdr.markForCheck();
        this.router.navigate(['/consulta-horario']);
      },
      error: (err: HttpErrorResponse) => {
        this.cargando = false;
        const msg = err.error && typeof err.error === 'object' && err.error.mensaje
          ? err.error.mensaje
          : err.status === 0
            ? 'No se pudo conectar con el servidor de autenticación (http://localhost:8082).'
            : 'Código o contraseña incorrectos.';
        this.error = msg;
        this.cdr.markForCheck();
      }
    });
  }
}
