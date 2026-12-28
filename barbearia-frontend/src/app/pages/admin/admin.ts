import { CARTAO_FIDELIDADE_ATIVO } from '../../utils/cartao-fidelidade-config';
import {
  BloqueioService,
  Bloqueio,
  BloqueioRequest,
  AgendamentoAfetado,
  ModalidadeBloqueio,
  StatusContatoBloqueio,
} from "../../services/bloqueio";

import { MatSelectModule } from "@angular/material/select";

import {
  Component,
  OnInit,
  DestroyRef,
  ChangeDetectorRef,
  LOCALE_ID,
  inject,
  ChangeDetectionStrategy,
} from "@angular/core";

import { CommonModule, registerLocaleData } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { MatFormFieldModule } from "@angular/material/form-field";
import { MatInputModule } from "@angular/material/input";
import { MatDatepickerModule } from "@angular/material/datepicker";

import { MatNativeDateModule, MAT_DATE_LOCALE } from "@angular/material/core";

import { AgendamentoService, type Comparecimento } from "../../services/agendamento";
import localePt from "@angular/common/locales/pt";
import { Router } from "@angular/router";
import { ThemeService } from "../../services/theme.service";
import { AuthService } from "../../services/auth.service";
import { DiaDisponivelService } from "../../services/dia-disponivel.service";
import { MatIconModule } from "@angular/material/icon";
import { forkJoin, Subscription, from, concatMap, map, catchError, of } from "rxjs";
import { takeUntilDestroyed } from "@angular/core/rxjs-interop";

import { ServicoService, Servico } from "../../services/servico.service";

import {
  BarbeiroService,
  Barbeiro,
  BarbeiroAdmin,
  BarbeiroCadastro,
  BarbeiroAtualizacao,
} from "../../services/barbeiro.service";

import {
  FuncionarioService,
  Funcionario,
} from "../../services/funcionario.service";

import { Notificacoes } from "./notificacoes";
import { Fidelizacao } from "./fidelizacao";
import { Conta } from "./conta";
import { diasDoMes, deslocarMes, correspondeAoDia, temReservaAtiva, linkClienteWhatsApp } from "./agenda-utils";
import { dataLocalISO } from "../../utils/datas";

registerLocaleData(localePt);

@Component({
  selector: "app-admin",
  imports: [
    CommonModule,
    FormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatDatepickerModule,
    MatNativeDateModule,
    MatSelectModule,
    MatIconModule,
    Notificacoes,
    Fidelizacao,
    Conta,
  ],
  templateUrl: "./admin.html",
  styleUrls: ["./admin.css", "./admin-operacional.css", "./admin-lote.css"],
  changeDetection: ChangeDetectionStrategy.Eager,
  providers: [
    { provide: LOCALE_ID, useValue: "pt-BR" },
    { provide: MAT_DATE_LOCALE, useValue: "pt-BR" },
  ],
})
export class Admin implements OnInit {
  readonly cartaoAtivo = CARTAO_FIDELIDADE_ATIVO;
  private themeService = inject(ThemeService);
  private destroyRef = inject(DestroyRef);

  secaoAtiva = "agendamentos";
  agendamentos: any[] = [];
  agendamentosFiltrados: any[] = [];
  carregando = true;
  erroAgenda = "";
  mensagemAgenda = "";
  cancelandoId: number | null = null;
  registrandoComparecimento: number | null = null;

  selecionadosLote = new Set<number>();
  loteTotal = 0;
  loteProcessados = 0;

  get elegiveisLote(): any[] {
    return this.agendamentosFiltrados.filter(a => this.podeConfirmarComparecimento(a));
  }

  get quantidadeSelecionadaLote(): number {
    return this.elegiveisLote.filter(a => this.selecionadosLote.has(a.id)).length;
  }

  get podeSelecionarLote(): boolean {
    return !this.carregando && this.registrandoComparecimento === null &&
      this.cancelandoId === null && !this.enviandoReagendamento && !this.reservaReagendada && !this.correcao;
  }

  selecionarTodosLote(checked: boolean): void {
    if (!this.podeSelecionarLote) return;
    this.selecionadosLote = new Set(checked ? this.elegiveisLote.map(a => a.id) : []);
  }

  alternarSelecaoLote(ag: any, checked: boolean): void {
    if (!this.podeSelecionarLote || !this.podeConfirmarComparecimento(ag) ||
        !this.agendamentosFiltrados.some(a => a.id === ag.id)) return;
    if (checked) this.selecionadosLote.add(ag.id);
    else this.selecionadosLote.delete(ag.id);
  }

  private revisarSelecaoLote(): void {
    const permitidos = new Set(this.elegiveisLote.map(a => a.id));
    this.selecionadosLote = new Set([...this.selecionadosLote].filter(id => permitidos.has(id)));
  }

  confirmarSelecionadosLote(): void {
    if (!this.podeSelecionarLote) return;
    const ids = this.elegiveisLote.filter(a => this.selecionadosLote.has(a.id)).map(a => a.id as number);
    if (!ids.length) return;
    if (!confirm("Confirmar " + ids.length + " atendimento(s) selecionado(s) como realizados e pagos? " +
      (this.cartaoAtivo ? "Cada atendimento confirmado adiciona um carimbo. Cortes gratuitos devem ser registrados individualmente. " : "") +
      "Verifique os clientes que não compareceram antes de continuar.")) return;
    this.registrandoComparecimento = -1;
    this.loteTotal = ids.length;
    this.loteProcessados = 0;
    this.mensagemAgenda = "";
    this.erroAgenda = "";
    let sucessos = 0, falhas = 0;
    // Um pedido por vez mantém a validação, idempotência e bloqueios existentes no backend.
    from(ids).pipe(
      concatMap(id => this.agendamentoService.registrarComparecimento(id, "REALIZADO", false).pipe(
        map(() => ({id, ok: true})), catchError(() => of({id, ok: false}))
      )),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe({
      next: resultado => {
        this.loteProcessados++;
        if (resultado.ok) { sucessos++; this.selecionadosLote.delete(resultado.id); }
        else falhas++;
        this.cdr.markForCheck();
      },
      complete: () => {
        if (this.destroyRef.destroyed) return;
        this.registrandoComparecimento = null;
        this.loteTotal = 0;
        this.loteProcessados = 0;
        this.mensagemAgenda = sucessos + " atendimento(s) confirmado(s)." +
          (falhas ? " " + falhas + " não confirmado(s). Revise a seleção restante e tente novamente." : this.cartaoAtivo ? " Cartões atualizados." : "");
        this.carregarAgendamentos();
        this.cdr.markForCheck();
      }
    });
  }

  correcao: { id: number; esperadoEm: string; escolha: string; motivo: string } | null = null;

  abrirCorrecao(ag: any): void {
    if (!this.isAdmin() || !ag.comparecimentoEm || this.registrandoComparecimento !== null) return;
    this.correcao = { id: ag.id, esperadoEm: ag.comparecimentoEm,
      escolha: ag.comparecimento === "NAO_REALIZADO" ? "REALIZADO" : "NAO_REALIZADO", motivo: "" };
  }

  salvarCorrecao(): void {
    const c = this.correcao;
    if (!c || !this.isAdmin() || this.registrandoComparecimento !== null || c.motivo.trim().length < 10 || (!this.cartaoAtivo && c.escolha === "RESGATE")) return;
    this.registrandoComparecimento = c.id;
    this.erroAgenda = "";
    this.mensagemAgenda = "";
    this.agendamentoService.corrigirComparecimento(c.id, c.escolha === "NAO_REALIZADO" ? "NAO_REALIZADO" : "REALIZADO",
      c.escolha === "RESGATE", c.esperadoEm, c.motivo.trim()).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.correcao = null;
        this.registrandoComparecimento = null;
        this.mensagemAgenda = this.cartaoAtivo ? "Correção registrada e cartão atualizado." : "Correção registrada.";
        this.carregarAgendamentos();
      },
      error: err => {
        this.registrandoComparecimento = null;
        this.erroAgenda = err.error?.erro ?? "Não foi possível corrigir o comparecimento.";
        this.cdr.markForCheck();
      }
    });
  }

  podeConfirmarComparecimento(ag: any): boolean {
    return ag.status === "AGENDADO" && ag.comparecimento === "PENDENTE" &&
      Number.isFinite(Date.parse(String(ag.dataHora) + "-03:00")) &&
      Number.isFinite(ag.duracaoMinutos) && ag.duracaoMinutos > 0 &&
      Date.parse(String(ag.dataHora) + "-03:00") + ag.duracaoMinutos * 60000 <= Date.now();
  }

  confirmarComparecimento(ag: any, decisao: Exclude<Comparecimento, "PENDENTE">, resgate = false): void {
    if (this.registrandoComparecimento !== null || !this.podeConfirmarComparecimento(ag) || (resgate && !this.cartaoAtivo)) return;
    const pergunta = resgate ? "Confirmar que este corte gratuito foi realizado e resgatar a recompensa?"
      : decisao === "REALIZADO" ? (this.cartaoAtivo ? "Confirmar atendimento realizado e adicionar um carimbo?" : "Confirmar atendimento realizado?")
      : (this.cartaoAtivo ? "Confirmar que o atendimento NÃO foi realizado? Nenhum carimbo será adicionado." : "Confirmar que o atendimento NÃO foi realizado?");
    if (!confirm(pergunta + " Correções posteriores exigem administrador e justificativa.")) return;
    this.registrandoComparecimento = ag.id;
    this.mensagemAgenda = "";
    this.agendamentoService.registrarComparecimento(ag.id, decisao, resgate).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.registrandoComparecimento = null;
        this.mensagemAgenda = resgate ? "Corte gratuito resgatado." : decisao === "REALIZADO" ? (this.cartaoAtivo ? "Atendimento confirmado. Cartão atualizado." : "Atendimento confirmado.") : "Atendimento não realizado.";
        this.carregarAgendamentos();
      },
      error: err => {
        this.registrandoComparecimento = null;
        this.mensagemAgenda = err.error?.erro ?? "Não foi possível confirmar o comparecimento.";
        this.cdr.markForCheck();
      }
    });
  }
  dataSelecionada: Date = new Date();
  hojeOperacional = new Date();

  constructor(
    private agendamentoService: AgendamentoService,
    private bloqueioService: BloqueioService,
    private authService: AuthService,
    private cdr: ChangeDetectorRef,
    private diaDisponivelService: DiaDisponivelService,
    private router: Router,
    private servicoService: ServicoService,
    private barbeiroService: BarbeiroService,
    private funcionarioService: FuncionarioService,
  ) {}

  get temaEscuro(): boolean {
    return this.themeService.darkMode;
  }

  get usuarioLogado(): string {
    return this.authService.getUsuario();
  }

  mesAtual: number = new Date().getMonth();
  anoAtual: number = new Date().getFullYear();
  diasCalendario: (number | null)[] = [];

  nomesMeses = [
    "Janeiro",
    "Fevereiro",
    "Março",
    "Abril",
    "Maio",
    "Junho",
    "Julho",
    "Agosto",
    "Setembro",
    "Outubro",
    "Novembro",
    "Dezembro",
  ];

  get nomeMes(): string {
    return this.nomesMeses[this.mesAtual];
  }

  gerarCalendario() {
    this.diasCalendario = diasDoMes(this.anoAtual, this.mesAtual);
  }

  mesAnterior() {
    const mes = deslocarMes(this.anoAtual, this.mesAtual, -1);
    this.anoAtual = mes.ano;
    this.mesAtual = mes.mes;
    this.gerarCalendario();
  }

  proximoMes() {
    const mes = deslocarMes(this.anoAtual, this.mesAtual, 1);
    this.anoAtual = mes.ano;
    this.mesAtual = mes.mes;
    this.gerarCalendario();
  }

  isHoje(dia: number): boolean {
    return correspondeAoDia(new Date(), this.anoAtual, this.mesAtual, dia);
  }

  isSelecionado(dia: number): boolean {
    return !!this.dataSelecionada && correspondeAoDia(this.dataSelecionada, this.anoAtual, this.mesAtual, dia);
  }

  temAgendamento(dia: number): boolean {
    return temReservaAtiva(this.agendamentos, this.anoAtual, this.mesAtual, dia);
  }

  selecionarDia(dia: number) {
    if (this.loteTotal) return;
    this.selecionadosLote.clear();
    this.dataSelecionada = new Date(this.anoAtual, this.mesAtual, dia);

    this.filtrarPorData();
  }

  toggleTema() {
    this.themeService.toggle();
  }

  ngOnInit() {
    this.carregarAgendamentos();
    this.gerarCalendario();
    this.carregarBarbeiros();
    if (!this.agendaGlobal()) {
      const id = this.authService.getBarbeiroId();
      this.bloqueioForm.barbeiroId = id;
      this.diaDisponivelForm.barbeiroId = id;
    }
    this.carregarDiasDisponiveis();
    if (this.podeGerenciarAgenda()) {
      this.carregarHistoricoBloqueios();
      this.carregarServicos();
    }

    if (this.isAdmin()) {
      this.carregarFuncionarios();
    }
  }

  carregarAgendamentos() {
    if (this.loteTotal) return;
    this.carregando = true;
    this.erroAgenda = "";

    const barbeiroId = this.authService.getBarbeiroId();

    if (!this.agendaGlobal() && !barbeiroId) {
      this.agendamentos = [];
      this.agendamentosFiltrados = [];
      this.erroAgenda = "Seu usuário não possui profissional vinculado.";
      this.carregando = false;
      return;
    }
    const obs = this.agendaGlobal()
      ? this.agendamentoService.listar()
      : this.agendamentoService.listarPorBarbeiro(barbeiroId!);

    obs.subscribe({
      next: (dados) => {
        this.agendamentos = dados;
        this.filtrarPorData();
        this.carregando = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.erroAgenda =
          err.error?.erro ?? "Não foi possível carregar a agenda.";
        this.agendamentos = [];
        this.agendamentosFiltrados = [];
        this.carregando = false;
        this.cdr.detectChanges();
      },
    });
  }

  filtrarPorData() {
    if (!this.dataSelecionada) {
      this.agendamentosFiltrados = [...this.agendamentos].sort(
        (a, b) => new Date(a.dataHora).getTime() - new Date(b.dataHora).getTime(),
      );
      this.revisarSelecaoLote();
      return;
    }

    const dataSel = new Date(this.dataSelecionada);

    this.agendamentosFiltrados = this.agendamentos.filter((ag) => {
      const dataAg = new Date(ag.dataHora);

      return (
        dataAg.getFullYear() === dataSel.getFullYear() &&
        dataAg.getMonth() === dataSel.getMonth() &&
        dataAg.getDate() === dataSel.getDate()
      );
    }).sort(
      (a, b) => new Date(a.dataHora).getTime() - new Date(b.dataHora).getTime(),
    );

    this.revisarSelecaoLote();
    this.cdr.detectChanges();
  }

  // Bloqueios

  bloqueios: any[] = [];
  historicoBloqueios: any[] = [];

  bloqueioForm = {
    barbeiroId: null as number | null,
    data: null as Date | null,
    modalidade: "HORARIO" as ModalidadeBloqueio,
    inicio: "08:00",
    fim: "08:30",
    turno: "MANHA" as "MANHA" | "TARDE",
    motivo: "",
  };

  previaBloqueios: AgendamentoAfetado[] = [];
  contatosBloqueio: AgendamentoAfetado[] = [];
  bloqueioCriadoId: number | null = null;
  mensagemBloqueio = "";
  ocupacaoBloqueio = false;
  previaConfirmada = false;
  private chavePreviaBloqueio: string | null = null;
  private consultaPreviaBloqueio?: Subscription;
  private consultaContatosBloqueio?: Subscription;

  horariosBloqueio = [
    "08:00",
    "08:30",
    "09:00",
    "09:30",
    "10:00",
    "10:30",
    "11:00",
    "11:15",
    "11:30",
    "12:00",
    "12:30",
    "13:00",
    "13:30",
    "14:00",
    "14:30",
    "15:00",
    "15:30",
    "16:00",
    "16:30",
    "17:00",
    "17:30",
    "18:00",
    "18:15",
    "18:30",
  ];

  horariosBloqueioFim = this.horariosBloqueio
    .filter((h) => h !== "08:00")
    .concat("11:45", "18:45", "19:00")
    .sort();

  cancelar(id: number) {
    if (this.cancelandoId !== null || this.enviandoReagendamento || this.loteTotal) return;
    if (!confirm("Deseja cancelar este agendamento?")) return;
    this.cancelandoId = id;
    this.contatoReagendamento = null;
    this.mensagemAgenda = "";
    this.agendamentoService
      .cancelar(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.cancelandoId = null;
          this.mensagemAgenda = "Agendamento cancelado.";
          this.carregarAgendamentos();
        },
        error: (err) => {
          this.cancelandoId = null;
          this.mensagemAgenda =
            err.error?.erro ?? "Não foi possível cancelar o agendamento.";
          this.cdr.markForCheck();
        },
      });
  }

  carregarBloqueios() {
    if (!this.bloqueioForm.data) {
      this.bloqueios = [];
      this.carregarHistoricoBloqueios();
      return;
    }

    const data = this.formatarData(this.bloqueioForm.data);

    this.bloqueioService.listarPorData(data).subscribe({
      next: (dados) => {
        this.bloqueios = dados;
        this.cdr.detectChanges();
      },
      error: (err) => console.error(err),
    });
  }

  carregarHistoricoBloqueios() {
    this.bloqueioService.listarTodos().subscribe({
      next: (dados) => {
        this.historicoBloqueios = dados;
        this.cdr.detectChanges();
      },
      error: (err) => console.error(err),
    });
  }

  verHistorico() {
    if (this.ocupacaoBloqueio) return;
    this.invalidarPreviaBloqueio();
    this.bloqueioForm.data = null;
    this.bloqueios = [];
    this.carregarHistoricoBloqueios();
  }

  invalidarPreviaBloqueio() {
    this.consultaPreviaBloqueio?.unsubscribe();
    this.chavePreviaBloqueio = null;
    this.previaConfirmada = false;
    this.previaBloqueios = [];
    this.ocupacaoBloqueio = false;
    this.mensagemBloqueio = "";
  }

  visualizarAfetados() {
    if (!this.podeGerenciarAgenda() || this.ocupacaoBloqueio) return;
    this.invalidarPreviaBloqueio();
    const request = this.montarBloqueioRequest();
    if (!request) {
      this.mensagemBloqueio =
        "Preencha profissional, data e um intervalo válido.";
      return;
    }
    const chave = JSON.stringify(request);
    this.ocupacaoBloqueio = true;
    this.consultaPreviaBloqueio = this.bloqueioService
      .previa(request)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (afetados) => {
          this.ocupacaoBloqueio = false;
          if (JSON.stringify(this.montarBloqueioRequest()) !== chave) return;
          this.chavePreviaBloqueio = chave;
          this.previaConfirmada = true;
          this.previaBloqueios = afetados;
          this.bloqueioCriadoId = null;
          this.contatosBloqueio = [];
          this.mensagemBloqueio =
            "Confira as reservas afetadas. Confirmar não cancela nem altera agendamentos.";
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.ocupacaoBloqueio = false;
          this.mensagemBloqueio =
            err.error?.erro ?? "Falha ao consultar os agendamentos afetados.";
          this.cdr.markForCheck();
        },
      });
  }

  criarBloqueio() {
    if (!this.podeGerenciarAgenda() || this.ocupacaoBloqueio) return;
    const request = this.montarBloqueioRequest();
    if (
      !request ||
      !this.previaConfirmada ||
      this.chavePreviaBloqueio !== JSON.stringify(request)
    ) {
      this.invalidarPreviaBloqueio();
      this.mensagemBloqueio =
        "Verifique os agendamentos afetados novamente antes de confirmar.";
      return;
    }
    if (
      !confirm(
        "Criar este bloqueio? Os agendamentos existentes serão preservados.",
      )
    )
      return;
    this.ocupacaoBloqueio = true;
    this.previaConfirmada = false;
    this.chavePreviaBloqueio = null;
    this.bloqueioService
      .criar(request)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (bloqueio) => {
          this.ocupacaoBloqueio = false;
          this.bloqueioCriadoId = bloqueio.id ?? null;
          this.contatosBloqueio = bloqueio.agendamentosAfetados ?? [];
          this.previaBloqueios = [];
          this.mensagemBloqueio =
            "Bloqueio criado. Contate os clientes manualmente; abertura do WhatsApp não confirma envio.";
          this.bloqueioForm.motivo = "";
          this.carregarBloqueios();
          this.carregarHistoricoBloqueios();
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.ocupacaoBloqueio = false;
          this.previaBloqueios = [];
          this.mensagemBloqueio =
            err.error?.erro ??
            "Não foi possível criar o bloqueio. Verifique a prévia novamente.";
          this.cdr.markForCheck();
        },
      });
  }

  consultarContatosBloqueio(id: number) {
    if (!this.podeGerenciarAgenda() || this.ocupacaoBloqueio) return;
    this.invalidarPreviaBloqueio();
    this.consultaContatosBloqueio?.unsubscribe();
    this.bloqueioCriadoId = id;
    this.contatosBloqueio = [];
    this.consultaContatosBloqueio = this.bloqueioService
      .listarAfetados(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (afetados) => {
          this.contatosBloqueio = afetados;
          this.mensagemBloqueio = afetados.length
            ? "Acompanhamento manual dos clientes afetados."
            : "Este bloqueio não possui clientes afetados.";
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.mensagemBloqueio =
            err.error?.erro ?? "Não foi possível consultar o acompanhamento.";
          this.cdr.markForCheck();
        },
      });
  }

  private montarBloqueioRequest(): BloqueioRequest | null {
    const { data, modalidade, inicio, fim, turno, motivo } = this.bloqueioForm;
    const barbeiroId = this.agendaGlobal() ? this.bloqueioForm.barbeiroId : this.authService.getBarbeiroId();

    if (
      !barbeiroId ||
      !data ||
      Number.isNaN(data.getTime()) ||
      this.formatarData(data) < this.formatarData(new Date())
    )
      return null;
    if (modalidade === "HORARIO" && (!inicio || !fim || fim <= inicio))
      return null;

    const request: BloqueioRequest = {
      barbeiroId,
      data: this.formatarData(data),
      modalidade,
      motivo,
    };

    if (modalidade === "HORARIO") {
      request.inicio = `${inicio}:00`;
      request.fim = `${fim}:00`;
    }

    if (modalidade === "TURNO") {
      request.turno = turno;
    }

    return request;
  }

  linkWhatsAppCliente(telefone: string | null | undefined): string | null {
    return linkClienteWhatsApp(telefone);
  }

  abrirWhatsApp(ag: AgendamentoAfetado) {
    if (!this.bloqueioCriadoId) return;

    const digits = (ag.telefoneCliente ?? "").replace(/\D/g, "");

    const numero =
      (digits.length === 12 || digits.length === 13) && digits.startsWith("55")
        ? digits
        : digits.length === 10 || digits.length === 11
          ? `55${digits}`
          : "";

    if (!numero) {
      alert(
        "O telefone deste cliente não possui formato válido para WhatsApp.",
      );
      return;
    }

    const original = new Date(ag.dataHoraOriginal);
    const data = original.toLocaleDateString("pt-BR");

    const hora = original.toLocaleTimeString("pt-BR", {
      hour: "2-digit",
      minute: "2-digit",
    });

    const mensagem =
      `Olá ${ag.nomeCliente}!\n\n` +
      `Será necessário reagendar seu atendimento originalmente marcado para ${data} às ${hora}. ` +
      `Por favor, indique outro dia ou horário que seja conveniente.\n\n` +
      `Alquimista Barbearia`;

    const url = `https://wa.me/${numero}?text=${encodeURIComponent(mensagem)}`;

    window.open(url, "_blank", "noopener,noreferrer");

    this.bloqueioService
      .atualizarContato(
        this.bloqueioCriadoId,
        ag.agendamentoId,
        "WHATSAPP_ABERTO",
      )
      .subscribe({
        next: () =>
          this.atualizarStatusLocal(ag.agendamentoId, "WHATSAPP_ABERTO"),
        error: (err) => console.error(err),
      });
  }

  atualizarContato(ag: AgendamentoAfetado, status: "REAGENDADO" | "CANCELADO") {
    if (!this.bloqueioCriadoId) return;

    this.bloqueioService
      .atualizarContato(this.bloqueioCriadoId, ag.agendamentoId, status)
      .subscribe({
        next: () => this.atualizarStatusLocal(ag.agendamentoId, status),
        error: (err) => {
          console.error(err);
          this.mensagemBloqueio =
            "Não foi possível atualizar o acompanhamento.";
        },
      });
  }

  private atualizarStatusLocal(id: number, status: StatusContatoBloqueio) {
    this.contatosBloqueio = this.contatosBloqueio.map((ag) =>
      ag.agendamentoId === id ? { ...ag, statusContato: status } : ag,
    );
  }

  nomeStatusContato(status: StatusContatoBloqueio): string {
    return {
      PENDENTE_CONTATO: "Pendente de contato",
      WHATSAPP_ABERTO: "WhatsApp aberto (envio não confirmado)",
      REAGENDADO: "Reagendado",
      CANCELADO: "Cancelado",
    }[status];
  }

  deletarBloqueio(id: number) {
    if (!confirm("Remover este bloqueio?")) return;

    this.bloqueioService.deletar(id).subscribe({
      next: () => {
        this.carregarBloqueios();
        this.carregarHistoricoBloqueios();
      },
      error: (err) => console.error(err),
    });
  }

  private formatarData(data: Date): string {
    return dataLocalISO(data);
  }

  menuAberto = false;
  menuFechando = false;

  toggleMenu() {
    if (this.menuAberto) {
      this.menuFechando = true;
      this.menuAberto = false;
      this.cdr.detectChanges();

      setTimeout(() => {
        this.menuFechando = false;
        this.cdr.detectChanges();
      }, 180);
    } else {
      this.menuAberto = true;
      this.menuFechando = false;
    }
  }

  isMobile(): boolean {
    return window.innerWidth <= 768;
  }

  isAdmin(): boolean {
    return this.authService.isAdmin();
  }

  agendaGlobal(): boolean {
    return this.isAdmin() && !this.authService.getBarbeiroId();
  }

  podeGerenciarAgenda(): boolean {
    return this.isAdmin() || !!this.authService.getBarbeiroId();
  }

  // Identifica o barbeiro vinculado ao funcionário.
  get barbeiroDoFuncionario(): Barbeiro | undefined {
    const id = this.authService.getBarbeiroId();

    return this.barbeiros.find((b) => b.id === id);
  }

  // Retorna o nome do barbeiro pelo ID.
  nomeBarbeiro(id: number): string {
    return (this.isAdmin() ? this.barbeirosAdmin : this.barbeiros).find((b) => b.id === id)?.nome ?? "Barbeiro";
  }

  navegarPara(secao: string): void {
    if (this.enviandoReagendamento || this.loteTotal) return;
    if (secao !== 'agendamentos') this.selecionadosLote.clear();
    if (["bloqueios", "liberacao", "servicos"].includes(secao) && !this.podeGerenciarAgenda()) return;
    if (secao === "profissionais" && !this.isAdmin()) return;
    if (secao !== "agendamentos") this.fecharReagendamento();
    this.secaoAtiva = secao;
    this.hojeOperacional = new Date();

    if (this.isMobile()) {
      this.toggleMenu();
      window.scrollTo({ top: 0, behavior: "smooth" });
    }
  }

  // Dias e horários disponíveis.

  carregarDiasDisponiveis() {
    const barbeiroId = this.agendaGlobal()
      ? this.diaDisponivelForm.barbeiroId
      : this.authService.getBarbeiroId();

    if (!barbeiroId) {
      this.diasDisponiveis = [];
      return;
    }

    this.diaDisponivelService.listarParaGerenciamento(barbeiroId).subscribe({
      next: (dados) => {
        this.diasDisponiveis = dados;
        this.cdr.detectChanges();
      },
      error: (err) => {
        console.error("Erro ao carregar dias disponíveis:", err);
        this.diasDisponiveis = [];
        this.cdr.detectChanges();
      },
    });
  }

  diasDisponiveis: any[] = [];
  salvandoLiberacao = false;
  mensagemLiberacao = "";

  diaDisponivelForm = {
    barbeiroId: null as number | null,
    data: null as Date | null,
    motivo: "",
    horario: null as string | null,
  };

  filtroFimDeSemana = (data: Date | null): boolean => {
    if (!data) return false;

    const dia = data.getDay();

    return dia === 0 || dia === 6;
  };

  criarDiaDisponivel() {
    if (!this.podeGerenciarAgenda() || this.salvandoLiberacao) return;
    const { data, motivo, horario } = this.diaDisponivelForm;
    const barbeiroId = this.agendaGlobal() ? this.diaDisponivelForm.barbeiroId : this.authService.getBarbeiroId();
    if (
      !barbeiroId ||
      !data ||
      Number.isNaN(data.getTime()) ||
      this.formatarData(data) < this.formatarData(new Date())
    ) {
      this.mensagemLiberacao =
        "Selecione o profissional e uma data atual ou futura.";
      return;
    }
    this.salvandoLiberacao = true;
    this.mensagemLiberacao = "";
    this.diaDisponivelService
      .criar({
        barbeiroId,
        data: this.formatarData(data),
        motivo,
        horario: horario ?? undefined,
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.salvandoLiberacao = false;
          this.diaDisponivelForm.motivo = "";
          this.diaDisponivelForm.horario = null;
          this.mensagemLiberacao = "Liberação especial cadastrada.";
          this.carregarDiasDisponiveis();
        },
        error: (err) => {
          this.salvandoLiberacao = false;
          this.mensagemLiberacao =
            err.error?.erro ?? "Não foi possível cadastrar a disponibilidade.";
          this.cdr.markForCheck();
        },
      });
  }

  deletarDiaDisponivel(id: number) {
    if (!this.podeGerenciarAgenda()) return;
    if (!confirm("Remover este dia liberado?")) return;

    this.diaDisponivelService.deletar(id).subscribe({
      next: () => this.carregarDiasDisponiveis(),
      error: (err) => console.error(err),
    });
  }

  // Serviços.

  servicos: Servico[] = [];
  servicoEditando: Servico | null = null;

  servicoForm = {
    barbeiroId: null as number | null,
    nome: "",
    preco: 0,
    duracaoMinutos: 30,
  };

  notificacao: string = "";

  carregarServicos() {
    if (!this.podeGerenciarAgenda()) return;
    (this.agendaGlobal() ? this.servicoService.listarTodos() : this.servicoService.listarMeus()).subscribe({
      next: (dados) => {
        this.servicos = dados;
        this.cdr.detectChanges();
      },
      error: (err) => console.error(err),
    });
  }

  salvarServico() {
    if (!this.podeGerenciarAgenda()) return;
    const barbeiroId = this.agendaGlobal() ? this.servicoForm.barbeiroId : this.authService.getBarbeiroId();
    if (!barbeiroId) {
      this.mostrarNotificacao("Selecione o barbeiro do serviço.");
      return;
    }
    if (
      !this.servicoForm.nome ||
      !this.servicoForm.preco ||
      !Number.isInteger(this.servicoForm.duracaoMinutos) ||
      this.servicoForm.duracaoMinutos < 1 ||
      this.servicoForm.duracaoMinutos > 660
    ) {
      alert("Preencha nome, preço e duração válida (1 a 660 minutos).");
      return;
    }

    const servico: Servico = {
      barbeiroId,
      nome: this.servicoForm.nome,
      preco: this.servicoForm.preco,
      duracaoMinutos: this.servicoForm.duracaoMinutos,
      ativo: this.servicoEditando?.ativo ?? true,
    };

    if (this.servicoEditando?.id) {
      this.servicoService
        .atualizar(this.servicoEditando.id, servico, !this.agendaGlobal())
        .subscribe({
          next: () => {
            this.cancelarEdicao();
            this.carregarServicos();
            this.mostrarNotificacao("✅ Serviço atualizado com sucesso!");
          },
          error: (err) => console.error(err),
        });
    } else {
      this.servicoService.criar(servico, !this.agendaGlobal()).subscribe({
        next: () => {
          this.cancelarEdicao();
          this.carregarServicos();
          this.mostrarNotificacao("✅ Serviço criado com sucesso!");
        },
        error: (err) => console.error(err),
      });
    }
  }

  mostrarNotificacao(msg: string) {
    this.notificacao = msg;
    this.cdr.detectChanges();

    setTimeout(() => {
      this.notificacao = "";
      this.cdr.detectChanges();
    }, 3000);
  }

  editarServico(s: Servico) {
    this.servicoEditando = s;

    this.servicoForm = {
      barbeiroId: s.barbeiroId ?? this.authService.getBarbeiroId(),
      nome: s.nome,
      preco: s.preco,
      duracaoMinutos: s.duracaoMinutos,
    };

    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  cancelarEdicao() {
    this.servicoEditando = null;

    this.servicoForm = {
      barbeiroId: this.agendaGlobal() ? this.servicoForm.barbeiroId : this.authService.getBarbeiroId(),
      nome: "",
      preco: 0,
      duracaoMinutos: 30,
    };
  }

  toggleServico(s: Servico) {
    const acao = s.ativo ? "retirar do catálogo (reservas existentes serão preservadas)" : "reativar";

    if (!confirm(`Deseja ${acao} o serviço "${s.nome}"?`)) {
      return;
    }

    if (!this.podeGerenciarAgenda()) return;
    this.servicoService.toggleAtivo(s.id!, !this.agendaGlobal()).subscribe({
      next: () => this.carregarServicos(),
      error: (err) => console.error(err),
    });
  }

  // Reagendamento autenticado; o backend cancela a reserva original
  // e cria a nova em uma única transação.
  reservaReagendada: any = null;
  contatoReagendamento: { url: string; mensagem: string } | null = null;

  private prepararContatoReagendamento(
    reserva: any,
    novo?: { dataHora: string; barbeiro: string; servico: string },
  ): { url: string; mensagem: string } | null {
    const digits = String(reserva?.cliente?.telefone ?? "").replace(/\D/g, "");
    const numero = /^55\d{10,11}$/.test(digits)
      ? digits
      : /^\d{10,11}$/.test(digits)
        ? "55" + digits
        : "";
    const formatar = (valor: string) => {
      const m = /^(\d{4})-(\d{2})-(\d{2})T((?:[01]\d|2[0-3]):[0-5]\d)/.exec(
        valor ?? "",
      );
      return m ? m[3] + "/" + m[2] + "/" + m[1] + " às " + m[4] : "";
    };
    const anterior = formatar(reserva?.dataHora);
    if (
      !numero ||
      !anterior ||
      !reserva?.cliente?.nome ||
      reserva.status === "CANCELADO"
    )
      return null;
    const inicio =
      "Olá, " + reserva.cliente.nome + "! Aqui é da Alquimista Barbearia.\n\n";
    const destino = novo ? formatar(novo.dataHora) : "";
    if (novo && !destino) return null;
    const mensagem = novo
      ? inicio +
        "Seu agendamento de " +
        anterior +
        " foi reagendado.\n\nNovo atendimento: " +
        destino +
        "\nBarbeiro: " +
        novo.barbeiro +
        "\nServiço: " +
        novo.servico +
        "\n\nSe precisar de outra data ou horário, responda a esta mensagem para combinarmos uma alternativa disponível."
      : inicio +
        "Precisamos combinar uma nova data para seu atendimento marcado para " +
        anterior +
        ".\n\nServiço: " +
        (reserva.servico?.nome ?? "Atendimento") +
        "\nBarbeiro: " +
        (reserva.barbeiro?.nome ?? "Barbearia") +
        "\n\nQual outra data e horário seriam melhores para você? A alteração será confirmada após verificarmos a disponibilidade.";
    return {
      url: "https://wa.me/" + numero + "?text=" + encodeURIComponent(mensagem),
      mensagem,
    };
  }

  get propostaReagendamento() {
    return this.prepararContatoReagendamento(this.reservaReagendada);
  }
  profissionaisReagendamento: Barbeiro[] = [];
  servicosReagendamento: Servico[] = [];
  get servicosDestino(): Servico[] {
    const id = this.reagendamentoForm.barbeiroId;
    return this.servicosReagendamento.filter(s => id && (s.barbeiroId == null || s.barbeiroId === id));
  }

  alterarProfissionalReagendamento() {
    if (!this.servicosDestino.some(s => s.id === this.reagendamentoForm.servicoId))
      this.reagendamentoForm.servicoId = null;
    this.consultarReagendamento();
  }
  horariosReagendamento: string[] = [];
  reagendamentoForm = {
    barbeiroId: null as number | null,
    servicoId: null as number | null,
    data: null as Date | null,
    horario: "",
  };
  hojeReagendamento = new Date();
  carregandoReagendamento = false;
  consultandoReagendamento = false;
  enviandoReagendamento = false;
  erroReagendamento = "";
  private catalogoReagendamento?: Subscription;
  private consultaReagendamento?: Subscription;

  reagendar(ag: any) {
    if (
      this.enviandoReagendamento ||
      this.cancelandoId !== null || this.loteTotal ||
      ag.status === "CANCELADO"
    )
      return;
    this.fecharReagendamento();
    this.reservaReagendada = ag;
    this.contatoReagendamento = null;
    this.mensagemAgenda = "";
    this.hojeReagendamento = new Date();
    this.carregarCatalogoReagendamento();
    window.scrollTo({ top: 0, behavior: "auto" });
  }

  carregarCatalogoReagendamento() {
    this.catalogoReagendamento?.unsubscribe();
    this.carregandoReagendamento = true;
    this.erroReagendamento = "";
    this.catalogoReagendamento = forkJoin({
      barbeiros: this.barbeiroService.listarAtivos(),
      servicos: this.servicoService.listarAtivos(),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ barbeiros, servicos }) => {
          const proprio = this.authService.getBarbeiroId();
          this.profissionaisReagendamento = this.agendaGlobal()
            ? barbeiros
            : barbeiros.filter((b) => b.id === proprio);
          this.servicosReagendamento = servicos;
          if (this.profissionaisReagendamento.length === 1) {
            this.reagendamentoForm.barbeiroId =
              this.profissionaisReagendamento[0].id;
          }
          this.carregandoReagendamento = false;
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.carregandoReagendamento = false;
          this.erroReagendamento =
            err.error?.erro ??
            "Não foi possível carregar os profissionais e serviços.";
          this.cdr.markForCheck();
        },
      });
  }

  consultarReagendamento() {
    this.consultaReagendamento?.unsubscribe();
    this.horariosReagendamento = [];
    this.reagendamentoForm.horario = "";
    this.erroReagendamento = "";
    this.consultandoReagendamento = false;
    const { barbeiroId, servicoId, data } = this.reagendamentoForm;
    if (!barbeiroId || !servicoId || !this.servicosDestino.some(s => s.id === servicoId) || !data || Number.isNaN(data.getTime()))
      return;
    if (this.formatarData(data) < this.formatarData(this.hojeReagendamento)) {
      this.erroReagendamento = "Escolha uma data atual ou futura.";
      return;
    }
    this.consultandoReagendamento = true;
    this.consultaReagendamento = this.agendamentoService
      .getHorariosDisponiveis(data, barbeiroId, servicoId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (horarios) => {
          this.horariosReagendamento = horarios;
          this.consultandoReagendamento = false;
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.consultandoReagendamento = false;
          this.erroReagendamento =
            err.error?.erro ?? "Não foi possível consultar horários.";
          this.cdr.markForCheck();
        },
      });
  }

  confirmarReagendamento() {
    const reserva = this.reservaReagendada;
    const { barbeiroId, servicoId, data, horario } = this.reagendamentoForm;
    if (
      this.enviandoReagendamento ||
      this.consultandoReagendamento ||
      !reserva ||
      !barbeiroId ||
      !servicoId ||
      !data ||
      !this.horariosReagendamento.includes(horario) ||
      !this.profissionaisReagendamento.some((b) => b.id === barbeiroId) ||
      !this.servicosDestino.some((s) => s.id === servicoId)
    )
      return;
    this.enviandoReagendamento = true;
    this.erroReagendamento = "";
    const dataHora =
      this.formatarData(data) +
      "T" +
      (horario.length === 5 ? horario + ":00" : horario);
    const destino = {
      dataHora,
      barbeiro: this.profissionaisReagendamento.find(
        (b) => b.id === barbeiroId,
      )!.nome,
      servico: this.servicosReagendamento.find((s) => s.id === servicoId)!.nome,
    };
    this.contatoReagendamento = null;
    this.agendamentoService
      .reagendar(reserva.id, { barbeiroId, servicoId, dataHora })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.enviandoReagendamento = false;
          this.fecharReagendamento();
          this.contatoReagendamento = this.prepararContatoReagendamento(
            reserva,
            destino,
          );
          this.mensagemAgenda =
            "Reagendamento confirmado. A reserva anterior foi cancelada e o novo horário foi registrado.";
          this.dataSelecionada = data;
          this.mesAtual = data.getMonth();
          this.anoAtual = data.getFullYear();
          this.gerarCalendario();
          this.carregarAgendamentos();
        },
        error: (err) => {
          this.enviandoReagendamento = false;
          const mensagem =
            err.error?.erro ??
            "Não foi possível reagendar. A reserva original permanece registrada.";
          if (err.status === 409) this.consultarReagendamento();
          this.erroReagendamento = mensagem;
          this.cdr.markForCheck();
        },
      });
  }

  fecharReagendamento() {
    if (this.enviandoReagendamento) return;
    this.catalogoReagendamento?.unsubscribe();
    this.consultaReagendamento?.unsubscribe();
    this.reservaReagendada = null;
    this.profissionaisReagendamento = [];
    this.servicosReagendamento = [];
    this.horariosReagendamento = [];
    this.reagendamentoForm = {
      barbeiroId: null,
      servicoId: null,
      data: null,
      horario: "",
    };
    this.carregandoReagendamento = false;
    this.consultandoReagendamento = false;
    this.erroReagendamento = "";
  }

  // Profissionais: barbeiros.

  // Lista usada nos seletores e na visualização do funcionário.
  barbeiros: Barbeiro[] = [];

  // Lista administrativa com telefone e estado ativo/inativo.
  barbeirosAdmin: BarbeiroAdmin[] = [];

  barbeiroEditando: BarbeiroAdmin | null = null;

  barbeiroForm: {
    nome: string;
    telefone: string;
    ativo: boolean | null;
  } = {
    nome: "",
    telefone: "",
    ativo: null,
  };

  notificacaoBarbeiro: string = "";

  carregarBarbeiros() {
    if (this.isAdmin()) {
      this.barbeiroService.listarTodos().subscribe({
        next: (dados) => {
          this.barbeirosAdmin = dados;
          this.barbeiros = this.agendaGlobal() ? dados : dados.filter(b => b.id === this.authService.getBarbeiroId());
          const ativos = dados.filter(b => b.ativo !== false);
          if (ativos.length === 1 && !this.servicoForm.barbeiroId)
            this.servicoForm.barbeiroId = ativos[0].id ?? null;
          this.cdr.detectChanges();
        },
        error: (err) => {
          console.error("Erro ao carregar barbeiros:", err);
          this.barbeirosAdmin = [];
          this.barbeiros = [];
          this.cdr.detectChanges();
        },
      });

      return;
    }

    const barbeiroId = this.authService.getBarbeiroId();

    if (!barbeiroId) {
      this.barbeiros = [];
      this.barbeirosAdmin = [];
      this.cdr.detectChanges();
      return;
    }

    this.barbeiroService.buscarPorId(barbeiroId).subscribe({
      next: (barbeiro) => {
        this.barbeiros = [barbeiro];
        this.barbeirosAdmin = [];
        this.cdr.detectChanges();
      },
      error: (err) => {
        console.error("Erro ao carregar barbeiro vinculado:", err);
        this.barbeiros = [];
        this.barbeirosAdmin = [];
        this.cdr.detectChanges();
      },
    });
  }

  salvarBarbeiro() {
    const nome = this.barbeiroForm.nome.trim();
    const telefone = this.barbeiroForm.telefone.trim();
    const ativo = this.barbeiroForm.ativo;

    if (!nome || !telefone) {
      alert("Preencha nome e telefone.");
      return;
    }

    if (ativo === null) {
      alert("Selecione se o profissional estará ativo ou inativo.");
      return;
    }

    const barbeiro: BarbeiroCadastro = {
      nome,
      telefone,
      ativo,
    };

    if (this.barbeiroEditando?.id) {
      const atualizacao: BarbeiroAtualizacao = {
        nome: barbeiro.nome,
        telefone: barbeiro.telefone,
        ativo: barbeiro.ativo,
      };

      this.barbeiroService
        .atualizar(this.barbeiroEditando.id, atualizacao)
        .subscribe({
          next: () => {
            this.cancelarEdicaoBarbeiro();
            this.carregarBarbeiros();
            this.mostrarNotificacaoBarbeiro(
              "✅ Profissional atualizado com sucesso!",
            );
          },
          error: (err) => {
            console.error(err);
            alert(
              err.error?.erro ?? "Não foi possível atualizar o profissional.",
            );
          },
        });

      return;
    }

    this.barbeiroService.criar(barbeiro).subscribe({
      next: () => {
        this.cancelarEdicaoBarbeiro();
        this.carregarBarbeiros();
        this.mostrarNotificacaoBarbeiro(
          "✅ Profissional cadastrado com sucesso!",
        );
      },
      error: (err) => {
        console.error(err);
        alert(err.error?.erro ?? "Não foi possível cadastrar o profissional.");
      },
    });
  }

  editarBarbeiro(b: BarbeiroAdmin) {
    this.barbeiroEditando = b;

    this.barbeiroForm = {
      nome: b.nome,
      telefone: b.telefone,
      ativo: b.ativo,
    };

    window.scrollTo({
      top: 0,
      behavior: "smooth",
    });
  }

  cancelarEdicaoBarbeiro() {
    this.barbeiroEditando = null;

    this.barbeiroForm = {
      nome: "",
      telefone: "",
      ativo: null,
    };
  }

  toggleBarbeiro(b: BarbeiroAdmin) {
    const acao = b.ativo ? "desativar" : "ativar";

    if (!confirm(`Deseja ${acao} o profissional "${b.nome}"?`)) {
      return;
    }

    this.barbeiroService.toggleAtivo(b.id).subscribe({
      next: () => {
        this.carregarBarbeiros();
        this.mostrarNotificacaoBarbeiro(
          `✅ Profissional ${b.ativo ? "desativado" : "ativado"} com sucesso!`,
        );
      },
      error: (err) => {
        console.error(err);
        alert(
          err.error?.erro ??
            "Não foi possível alterar o estado do profissional.",
        );
      },
    });
  }

  mostrarNotificacaoBarbeiro(msg: string) {
    this.notificacaoBarbeiro = msg;
    this.cdr.detectChanges();

    setTimeout(() => {
      this.notificacaoBarbeiro = "";
      this.cdr.detectChanges();
    }, 3000);
  }

  // Funcionários (acesso ao painel).

  funcionarios: Funcionario[] = [];
  funcionarioEditando: Funcionario | null = null;

  funcionarioForm = {
    nome: "",
    usuario: "",
    senha: "",
    barbeiroId: null as number | null,
  };

  notificacaoFuncionario: string = "";

  carregarFuncionarios() {
    this.funcionarioService.listarTodos().subscribe({
      next: (dados) => {
        this.funcionarios = dados.filter(f => f.role !== "ADMIN");
        this.cdr.detectChanges();
      },
      error: (err) => console.error(err),
    });
  }

  salvarFuncionario() {
    if (!this.funcionarioForm.nome || !this.funcionarioForm.usuario) {
      alert("Preencha nome e usuário.");
      return;
    }

    if (!this.funcionarioForm.barbeiroId) {
      alert("Selecione o barbeiro associado ao funcionário.");
      return;
    }

    if (!this.funcionarioEditando && !this.funcionarioForm.senha) {
      alert("Preencha a senha.");
      return;
    }

    const funcionario: Funcionario = {
      nome: this.funcionarioForm.nome,
      usuario: this.funcionarioForm.usuario,
      senha: this.funcionarioForm.senha || undefined,
      ativo: this.funcionarioEditando?.ativo ?? true,
      barbeiroId: this.funcionarioForm.barbeiroId,
    };

    if (this.funcionarioEditando?.id) {
      this.funcionarioService
        .atualizar(this.funcionarioEditando.id, funcionario)
        .subscribe({
          next: () => {
            this.cancelarEdicaoFuncionario();
            this.carregarFuncionarios();
            this.notificacaoFuncionario =
              "✅ Funcionário atualizado com sucesso!";

            setTimeout(() => {
              this.notificacaoFuncionario = "";
              this.cdr.detectChanges();
            }, 3000);
          },
          error: (err) => console.error(err),
        });
    } else {
      this.funcionarioService.criar(funcionario).subscribe({
        next: () => {
          this.cancelarEdicaoFuncionario();
          this.carregarFuncionarios();
          this.notificacaoFuncionario =
            "✅ Funcionário cadastrado com sucesso!";

          setTimeout(() => {
            this.notificacaoFuncionario = "";
            this.cdr.detectChanges();
          }, 3000);
        },
        error: (err) => console.error(err),
      });
    }
  }

  editarFuncionario(f: Funcionario) {
    this.funcionarioEditando = f;

    this.funcionarioForm = {
      nome: f.nome,
      usuario: f.usuario,
      senha: "",
      barbeiroId: f.barbeiroId ?? null,
    };

    window.scrollTo({
      top: 0,
      behavior: "smooth",
    });
  }

  cancelarEdicaoFuncionario() {
    this.funcionarioEditando = null;

    this.funcionarioForm = {
      nome: "",
      usuario: "",
      senha: "",
      barbeiroId: null,
    };
  }

  toggleFuncionario(f: Funcionario) {
    const acao = f.ativo ? "pausar" : "reativar";

    if (!confirm(`Deseja ${acao} o acesso de "${f.nome}"?`)) {
      return;
    }

    this.funcionarioService.toggleAtivo(f.id!).subscribe({
      next: () => this.carregarFuncionarios(),
      error: (err) => console.error(err),
    });
  }

  deletarFuncionario(f: Funcionario) {
    if (!confirm(`Deseja remover permanentemente "${f.nome}"?`)) {
      return;
    }

    this.funcionarioService.deletar(f.id!).subscribe({
      next: () => this.carregarFuncionarios(),
      error: (err) => console.error(err),
    });
  }

  // Encerra a sessão e redireciona para o login.

  logout() {
    this.authService.logout();
    this.router.navigate(["/admin/login"]);
  }
}
