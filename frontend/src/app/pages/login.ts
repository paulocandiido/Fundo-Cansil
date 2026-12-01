import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Api } from '../core/api';
import { AuthArtwork, UiIcon } from '../shared/ui';

@Component({
  selector: 'app-login', imports: [ReactiveFormsModule, RouterLink, AuthArtwork, UiIcon],
  templateUrl: './login.html',
})
export class LoginPage {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly query = inject(ActivatedRoute).snapshot.queryParamMap;
  readonly cadastrado = this.query.get('cadastro') === 'sucesso';
  readonly expirada = this.query.get('sessao') === 'expirada';
  readonly enviando = signal(false);
  readonly erro = signal('');
  readonly mostrarSenha = signal(false);
  readonly form = inject(FormBuilder).nonNullable.group({ email: ['', [Validators.required, Validators.email]], senha: ['', Validators.required] });
  invalido(campo: 'email' | 'senha') { const control = this.form.controls[campo]; return control.touched && control.invalid; }
  enviar() {
    if (this.enviando()) return;
    this.form.controls.email.setValue(this.form.controls.email.value.trim());
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.erro.set(''); this.enviando.set(true);
    this.api.entrar(this.form.getRawValue()).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.enviando.set(false)))
      .subscribe({ next: () => { this.form.controls.senha.reset(); void this.router.navigateByUrl('/carteira'); }, error: (erro: Error) => { this.erro.set(erro.message); this.form.controls.senha.reset(); } });
  }
}
