import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription } from 'rxjs';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-acceso-registro',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './acceso-registro.component.html',
  styleUrl: './acceso-registro.component.scss'
})
export class AccesoRegistroComponent implements OnInit, OnDestroy {
  codigo = '';
  password = '';
  mostrarPassword = false;
  cargando = false;
  error = '';

  private sub?: Subscription;

  constructor(
    private authService: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    if (this.authService.isAuthenticated()) {
      this.router.navigate(['/consulta-horario']);
    }
  }

  ngOnDestroy(): void {
    this.sub?.unsubscribe();
  }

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
    this.authService.limpiarAvisoSeguridad();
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

    this.sub?.unsubscribe();
    this.sub = this.authService.login(cod, this.password).subscribe({
      next: () => {
        this.cargando = false;
        this.cdr.markForCheck();
        this.router.navigate(['/consulta-horario']);
      },
      error: (err: HttpErrorResponse) => {
        this.cargando = false;
        const msg = err.error && typeof err.error === 'object' && (err.error.message || err.error.mensaje)
          ? (err.error.message || err.error.mensaje)
          : err.status === 0
            ? 'No se pudo conectar con el servidor de autenticación.'
            : 'Código o contraseña incorrectos.';
        this.error = msg;
        this.cdr.markForCheck();
      }
    });
  }
}
