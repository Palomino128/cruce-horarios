import { Component, signal } from '@angular/core';
import { AsyncPipe } from '@angular/common';
import { RouterOutlet } from '@angular/router';
import { NavbarComponent } from './components/navbar/navbar.component';
import { AuthService } from './services/auth.service';

@Component({
  imports: [RouterOutlet, NavbarComponent, AsyncPipe],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App {
  protected readonly title = signal('frontend-horarios');

  constructor(protected readonly authService: AuthService) {}

  cerrarAvisoSeguridad(): void {
    this.authService.limpiarAvisoSeguridad();
  }
}
