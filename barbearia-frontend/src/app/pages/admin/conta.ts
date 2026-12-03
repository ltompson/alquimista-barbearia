import { Component, DestroyRef, inject } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { Router } from "@angular/router";
import { takeUntilDestroyed } from "@angular/core/rxjs-interop";
import { AuthService } from "../../services/auth.service";

@Component({
  selector: "app-conta",
  imports: [CommonModule, FormsModule],
  templateUrl: "./conta.html",
  styleUrl: "./conta.css",
})
export class Conta {
  readonly auth = inject(AuthService);
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);
  senhaAtual = "";
  novaSenha = "";
  confirmacao = "";
  senhaCodigo = "";
  codigo = "";
  novoAdmin = {nome: "", usuario: "", senha: "", confirmacao: "", senhaAtual: ""};
  ocupado = false;
  erro = "";
  mensagem = "";

  private iniciar() {
    this.ocupado = true;
    this.erro = "";
    this.mensagem = "";
  }

  private falhar(err: any) {
    this.ocupado = false;
    this.erro = err.error?.erro || "Não foi possível concluir. Confira os dados e tente novamente.";
  }

  alterarSenha() {
    if (this.ocupado) return;
    if (this.novaSenha !== this.confirmacao) {
      this.erro = "As senhas precisam ser iguais.";
      return;
    }
    this.iniciar();
    this.auth.alterarSenha(this.senhaAtual, this.novaSenha)
      .pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.senhaAtual = this.novaSenha = this.confirmacao = this.codigo = "";
        this.auth.logout();
        this.router.navigate(["/admin/login"], {state: {senhaAlterada: true}});
      },
      error: err => {
        this.senhaAtual = this.novaSenha = this.confirmacao = "";
        this.falhar(err);
      }
    });
  }

  gerarCodigo() {
    if (this.ocupado) return;
    this.iniciar();
    this.codigo = "";
    this.auth.gerarCodigoRecuperacao(this.senhaCodigo)
      .pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: res => {
        this.senhaCodigo = "";
        this.codigo = res.codigo;
        this.ocupado = false;
        this.mensagem = "Código gerado. Guarde em um local seguro.";
      },
      error: err => { this.senhaCodigo = ""; this.falhar(err); }
    });
  }

  criarAdministrador() {
    if (this.ocupado || !this.auth.isAdmin()) return;
    if (this.novoAdmin.senha !== this.novoAdmin.confirmacao) {
      this.erro = "As senhas precisam ser iguais.";
      return;
    }
    this.iniciar();
    const {nome, usuario, senha, senhaAtual} = this.novoAdmin;
    this.auth.criarAdministrador({nome, usuario, senha, senhaAtual})
      .pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.novoAdmin = {nome: "", usuario: "", senha: "", confirmacao: "", senhaAtual: ""};
        this.ocupado = false;
        this.mensagem = "Novo administrador cadastrado. A conta tem acesso total ao painel.";
      },
      error: err => {
        this.novoAdmin.senha = this.novoAdmin.confirmacao = this.novoAdmin.senhaAtual = "";
        this.falhar(err);
      }
    });
  }
}
