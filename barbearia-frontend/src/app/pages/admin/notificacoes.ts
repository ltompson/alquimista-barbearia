import {
  Component,
  ChangeDetectorRef,
  inject,
  OnInit,
  ChangeDetectionStrategy,
} from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { HttpClient } from "@angular/common/http";
import { firstValueFrom } from "rxjs";

type Device = {
  id: number;
  nome: string;
  novos: boolean;
  cancelamentos: boolean;
  reagendamentos: boolean;
  ultimoStatus?: string;
  detalhesDisponiveis?: boolean;
  exibirCliente?: boolean;
};
type Config = { habilitado: boolean; chavePublica: string };

@Component({
  selector: "app-notificacoes",
  imports: [CommonModule, FormsModule],
  template: `<div class="push-grid">
    <div class="push-card">
      <h3>Receba avisos no celular</h3>
      <p>
        Ative neste dispositivo. No iPhone, adicione o painel à Tela de Início e
        abra o aplicativo instalado. No Android, use a opção de instalação do
        navegador.
      </p>
      <p class="push-info">
        O aviso mostra serviço, data e horário dos agendamentos do barbeiro
        vinculado à sua conta. Contas sem vínculo não recebem avisos de agenda.
        O nome do cliente é opcional; habilite somente em aparelho particular.
        O telefone permanece no painel.
      </p>
      <p *ngIf="!suportado">
        Este navegador não suporta Web Push ou não está em HTTPS.
      </p>
      <p *ngIf="!config?.habilitado">
        Notificações ainda não habilitadas no servidor.
      </p>
      <label for="push-nome">Nome deste dispositivo</label>
      <input
        id="push-nome"
        [(ngModel)]="nome"
        maxlength="80"
        placeholder="Meu celular"
      />
      <label class="check"
        ><input type="checkbox" [(ngModel)]="novos" /> Novos agendamentos</label
      >
      <label class="check"
        ><input type="checkbox" [(ngModel)]="cancelamentos" />
        Cancelamentos</label
      >
      <label class="check"
        ><input type="checkbox" [(ngModel)]="reagendamentos" />
        Reagendamentos</label
      >
      <label class="check"
        ><input type="checkbox" [(ngModel)]="exibirCliente" /> Exibir nome do
        cliente na notificação</label
      >
      <button
        class="principal"
        type="button"
        [disabled]="
          ocupado || !suportado || !config?.habilitado || !nome.trim()
        "
        (click)="ativar()"
      >
        Ativar / salvar neste dispositivo
      </button>
      <button
        type="button"
        [disabled]="ocupado || !suportado || !config?.habilitado"
        (click)="desativar()"
      >
        Desativar neste dispositivo
      </button>
      <p role="status" aria-live="polite">{{ mensagem }}</p>
    </div>
    <div class="push-card">
      <h3>Dispositivos cadastrados</h3>
      <p>
        Até três por conta. Revogue dispositivos que não utiliza mais. A entrega
        depende do navegador e das permissões.
      </p>
      <button type="button" [disabled]="ocupado" (click)="carregar()">
        Atualizar situação
      </button>
      <p *ngIf="!dispositivos.length">Nenhum dispositivo cadastrado.</p>
      <article *ngFor="let d of dispositivos">
        <strong>{{ d.nome }}</strong>
        <small>{{ d.ultimoStatus || "Sem teste registrado" }}</small>
        <p>
          {{
            d.detalhesDisponiveis
              ? "Avisos detalhados"
              : "Avisos genéricos — salve novamente neste aparelho"
          }}{{ d.exibirCliente ? " · Nome habilitado" : "" }}
        </p>
        <p>
          {{ d.novos ? "Novos · " : ""
          }}{{ d.cancelamentos ? "Cancelamentos · " : ""
          }}{{ d.reagendamentos ? "Reagendamentos" : "" }}
        </p>
        <div class="push-actions">
          <button type="button" [disabled]="ocupado" (click)="testar(d.id)">
            Enviar teste
          </button>
          <button type="button" [disabled]="ocupado" (click)="remover(d.id)">
            Revogar
          </button>
        </div>
      </article>
    </div>
  </div>`,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [
    `
      .push-grid {
        display: grid;
        grid-template-columns: repeat(auto-fit, minmax(min(100%, 320px), 1fr));
        gap: 16px;
      }
      .push-card {
        background: var(--card-bg);
        border: 1px solid var(--card-borda);
        border-radius: 12px;
        padding: 20px;
        min-width: 0;
        color: var(--texto);
        display: grid;
        gap: 12px;
        align-content: start;
      }
      .push-card h3,
      .push-card p {
        margin: 0;
      }
      .push-card p {
        line-height: 1.5;
        font-size: 0.88rem;
      }
      .push-info {
        border-left: 3px solid #c9a84c;
        padding-left: 12px;
      }
      .push-card input:not([type="checkbox"]) {
        width: 100%;
        padding: 10px;
        border: 1px solid var(--card-borda);
        background: var(--campo-bg);
        color: var(--texto);
        border-radius: 7px;
      }
      .check {
        display: flex;
        align-items: center;
        gap: 10px;
        font-size: 0.9rem;
      }
      .check input {
        width: 18px;
        height: 18px;
        accent-color: #a07830;
      }
      .push-card button {
        min-height: 44px;
        border: 1px solid var(--card-borda);
        background: var(--campo-bg);
        color: var(--texto);
        border-radius: 8px;
        padding: 8px;
        font-weight: 600;
        cursor: pointer;
      }
      .push-card button.principal {
        background: #c9a84c;
        color: #17120a;
      }
      .push-card button:disabled {
        opacity: 0.5;
        cursor: not-allowed;
      }
      .push-card article {
        padding: 12px;
        border: 1px solid var(--card-borda);
        border-radius: 8px;
        display: grid;
        gap: 8px;
        overflow-wrap: anywhere;
      }
      .push-actions {
        display: flex;
        gap: 8px;
        flex-wrap: wrap;
      }
      .push-actions button {
        flex: 1;
      }
      .push-card small {
        color: var(--texto-sec);
      }
    `,
  ],
})
export class Notificacoes implements OnInit {
  private http = inject(HttpClient);
  private cdr = inject(ChangeDetectorRef);
  readonly suportado =
    typeof window !== "undefined" &&
    window.isSecureContext &&
    "serviceWorker" in navigator &&
    "PushManager" in window &&
    "Notification" in window;
  config?: Config;
  dispositivos: Device[] = [];
  ocupado = false;
  nome = "Meu celular";
  novos = true;
  cancelamentos = true;
  reagendamentos = true;
  exibirCliente = false;
  mensagem = "";
  private base = "/api/notificacoes";
  ngOnInit() {
    void this.carregar();
  }
  private async executar(action: () => Promise<void>) {
    if (this.ocupado) return;
    this.ocupado = true;
    this.mensagem = "";
    try {
      await action();
    } catch {
      this.mensagem =
        "Não foi possível concluir. Confira a permissão, a configuração e tente novamente.";
    } finally {
      this.ocupado = false;
      this.cdr.markForCheck();
    }
  }
  private async lista() {
    this.dispositivos = await firstValueFrom(
      this.http.get<Device[]>(this.base + "/dispositivos"),
    );
  }
  carregar() {
    return this.executar(async () => {
      this.config = await firstValueFrom(
        this.http.get<Config>(this.base + "/config"),
      );
      if (this.config.habilitado) await this.lista();
    });
  }
  ativar() {
    return this.executar(async () => {
      if (!this.config?.habilitado || !this.suportado) return;
      const permissao = await Notification.requestPermission();
      if (permissao !== "granted") {
        this.mensagem = "Permissão de notificações não concedida.";
        return;
      }
      await navigator.serviceWorker.register("/painel-sw.js", { scope: "/" });
      const reg = await navigator.serviceWorker.ready;
      const key = this.config.chavePublica
        .replace(/-/g, "+")
        .replace(/_/g, "/");
      const bytes = Uint8Array.from(
        atob(key + "=".repeat((4 - (key.length % 4)) % 4)),
        (c) => c.charCodeAt(0),
      );
      let sub = await reg.pushManager.getSubscription();
      if (!sub)
        sub = await reg.pushManager.subscribe({
          userVisibleOnly: true,
          applicationServerKey: bytes,
        });
      const keys = sub.toJSON().keys;
      if (!keys?.["p256dh"] || !keys?.["auth"])
        throw new Error("Chaves de inscrição ausentes");
      await firstValueFrom(
        this.http.post(this.base + "/dispositivos", {
          endpoint: sub.endpoint,
          nome: this.nome.trim(),
          novos: this.novos,
          cancelamentos: this.cancelamentos,
          reagendamentos: this.reagendamentos,
          p256dh: keys["p256dh"],
          auth: keys["auth"],
          exibirCliente: this.exibirCliente,
        }),
      );
      this.mensagem =
        "Dispositivo cadastrado. Envie um teste para confirmar o recebimento.";
      await this.lista();
    });
  }
  desativar() {
    return this.executar(async () => {
      const reg = await navigator.serviceWorker.getRegistration("/");
      const sub = await reg?.pushManager.getSubscription();
      if (sub) {
        await firstValueFrom(
          this.http.post(this.base + "/desativar", { endpoint: sub.endpoint }),
        );
        await sub.unsubscribe();
      }
      this.mensagem = "Notificações desativadas neste navegador.";
      await this.lista();
    });
  }
  remover(id: number) {
    return this.executar(async () => {
      await firstValueFrom(this.http.delete(this.base + "/dispositivos/" + id));
      this.mensagem = "Dispositivo revogado.";
      await this.lista();
    });
  }
  testar(id: number) {
    return this.executar(async () => {
      await firstValueFrom(
        this.http.post(this.base + "/dispositivos/" + id + "/teste", {}),
      );
      this.mensagem =
        "Teste solicitado. Confira o celular e atualize a situação em instantes.";
    });
  }
}
