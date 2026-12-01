import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Api } from '../core/api';
import { limiteSenhaUtf8, senhasIguais } from '../core/validadores';
import { AuthArtwork, UiIcon } from '../shared/ui';

@Component({
  selector: 'app-cadastro', imports: [ReactiveFormsModule, RouterLink, AuthArtwork, UiIcon],
  templateUrl: './cadastro.html',
})
export class CadastroPage {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly enviando = signal(false);
  readonly erro = signal('');
  readonly mostrarSenha = signal(false);
  readonly mostrarConfirmacao = signal(false);
  readonly form = inject(FormBuilder).nonNullable.group({
    nome: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    cpf: ['', [Validators.required, Validators.pattern(/^(?:\d{11}|\d{3}\.\d{3}\.\d{3}-\d{2})$/)]],
    senha: ['', [Validators.required, Validators.minLength(8), limiteSenhaUtf8]],
    confirmacao: ['', Validators.required],
  }, { validators: senhasIguais });
  invalido(campo: keyof typeof this.form.controls) { const control = this.form.controls[campo]; return control.touched && control.invalid; }
  confirmacaoInvalida() { return this.form.controls.confirmacao.touched && (this.form.controls.confirmacao.invalid || this.form.hasError('senhasDiferentes')); }
  enviar() {
    if (this.enviando()) return;
    for (const campo of ['nome', 'email', 'cpf'] as const) this.form.controls[campo].setValue(this.form.controls[campo].value.trim());
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const { confirmacao, ...dados } = this.form.getRawValue();
    this.erro.set(''); this.enviando.set(true);
    this.api.cadastrar(dados).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.enviando.set(false)))
      .subscribe({ next: () => { this.form.reset(); void this.router.navigate(['/login'], { queryParams: { cadastro: 'sucesso' } }); }, error: (erro: Error) => this.erro.set(erro.message) });
  }
}
