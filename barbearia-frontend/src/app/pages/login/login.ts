import { Component, ChangeDetectionStrategy } from "@angular/core";
import {
  FormBuilder,
  FormGroup,
  Validators,
  ReactiveFormsModule,
} from "@angular/forms";
import { Router } from "@angular/router";
import { CommonModule } from "@angular/common";
import { MatFormFieldModule } from "@angular/material/form-field";
import { MatInputModule } from "@angular/material/input";
import { MatButtonModule } from "@angular/material/button";
import { AuthService } from "../../services/auth.service";
import { ThemeService } from "../../services/theme.service";

@Component({
  selector: "app-login",
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
  ],
  templateUrl: "./login.html",
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: "./login.css",
})
export class Login {
  form: FormGroup;
  erro = "";
  mostrarSenha = false;
  carregando = false;
  recuperando = false;
  mensagem = '';
  recuperacaoForm: FormGroup;

  constructor(
    private fb: FormBuilder,
    private router: Router,
    private authService: AuthService,
    public theme: ThemeService,
  ) {
    this.form = this.fb.group({
      usuario: ["", Validators.required],
      senha: ["", Validators.required],
    });
    this.recuperacaoForm = this.fb.group({
      usuario: ["", Validators.required],
      codigo: ["", Validators.required],
      novaSenha: ["", [Validators.required, Validators.minLength(12)]],
      confirmacao: ["", Validators.required],
    });
    if (this.router.currentNavigation()?.extras.state?.['senhaAlterada']) {
      this.mensagem = "Senha alterada. Entre novamente.";
    }
  }

  alternarRecuperacao() {
    if (this.carregando) return;
    this.recuperando = !this.recuperando;
    this.erro = "";
    this.mensagem = "";
    this.form.get("senha")?.reset("");
    this.recuperacaoForm.reset({usuario: this.form.get("usuario")?.value || ""});
  }

  recuperarSenha() {
    if (this.carregando) return;
    this.erro = "";
    if (this.recuperacaoForm.invalid) {
      this.recuperacaoForm.markAllAsTouched();
      return;
    }
    const {usuario, codigo, novaSenha, confirmacao} = this.recuperacaoForm.value;
    if (novaSenha !== confirmacao) {
      this.erro = "As senhas precisam ser iguais.";
      return;
    }
    this.carregando = true;
    this.authService.recuperarSenha(usuario.trim(), codigo.trim(), novaSenha).subscribe({
      next: () => {
        this.authService.logout();
        this.carregando = false;
        this.recuperando = false;
        this.recuperacaoForm.reset();
        this.form.reset({usuario, senha: ""});
        this.mensagem = "Senha redefinida. Entre com a nova senha.";
      },
      error: err => {
        this.carregando = false;
        this.erro = err.error?.erro || "Não foi possível recuperar a senha. Confira os dados.";
        this.recuperacaoForm.patchValue({novaSenha: "", confirmacao: ""});
      }
    });
  }

  entrar() {
    if (this.carregando) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.carregando = true;
    this.erro = "";

    const { usuario, senha } = this.form.value;

    this.authService.login(usuario, senha).subscribe({
      next: (res: any) => {
        localStorage.setItem("jwt", res.token);
        localStorage.setItem("role", res.role);
        this.router.navigate(["/admin/painel"]);
      },
      error: (err) => {
        this.erro = [0, 502, 503, 504].includes(err.status)
          ? "Serviço temporariamente indisponível. Tente novamente em alguns instantes."
          : typeof err.error === "string" && err.error.length < 250
            ? err.error
            : err.error?.erro ||
              "Não foi possível entrar. Confira os dados e tente novamente.";
        this.carregando = false;
      },
    });
  }
}
