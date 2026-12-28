import { CARTAO_FIDELIDADE_ATIVO } from '../../utils/cartao-fidelidade-config';
import { duracaoLegivel, calcularFim, filtrarTurno } from "./agendamento-utils";
import { linkConfirmacaoWhatsApp, mensagemComprovante } from "./confirmacao-utils";
import { dataLocalISO } from "../../utils/datas";
import {
  Component,
  Injectable,
  signal,
  OnInit,
  inject,
  ChangeDetectorRef,
  ViewChild,
  ElementRef,
  Injector,
  afterNextRender,
  ChangeDetectionStrategy,
} from "@angular/core";
import {
  AbstractControl,
  FormBuilder,
  FormGroup,
  FormGroupDirective,
  Validators,
  ReactiveFormsModule,
} from "@angular/forms";
import { MatFormFieldModule } from "@angular/material/form-field";
import { MatInputModule } from "@angular/material/input";
import { MatSelectModule } from "@angular/material/select";
import { MatDatepickerModule, MatCalendar, MatCalendarCellClassFunction } from "@angular/material/datepicker";
import { MatNativeDateModule, MAT_DATE_LOCALE } from "@angular/material/core";
import { MatButtonModule } from "@angular/material/button";
import { MatSnackBar, MatSnackBarModule } from "@angular/material/snack-bar";
import { MatTabsModule } from "@angular/material/tabs";
import { MatIconModule } from "@angular/material/icon";
import { MatDividerModule } from "@angular/material/divider";
import { AgendamentoService, type CartaoFidelidade } from "../../services/agendamento";
import { CartaoFidelidadeComponent } from "../../components/cartao-fidelidade/cartao-fidelidade";
import { ThemeService } from "../../services/theme.service";
import { CommonModule, DOCUMENT } from "@angular/common";
import { DomSanitizer, SafeResourceUrl } from "@angular/platform-browser";
import { DiaDisponivelService } from "../../services/dia-disponivel.service";
import { ServicoService, Servico } from "../../services/servico.service";
import { BarbeiroService, Barbeiro } from "../../services/barbeiro.service";
import { forkJoin, Subscription, Subject, startWith, map, distinctUntilChanged } from "rxjs";
import { takeUntilDestroyed } from "@angular/core/rxjs-interop";
import { DestroyRef } from "@angular/core";

type ReservaLocal = {
  profissional: string;
  servico: string;
  data: Date;
  horario: string;
  duracaoMinutos: number;
};

// Canal restrito à instância do formulário (inclusive o calendário no overlay).
@Injectable()
class CalendarioLotacao {
  readonly mes = new Subject<Date>();
  readonly atualizar = new Subject<void>();
  readonly estado = signal<"inicial" | "carregando" | "pronto" | "erro">("inicial");
}

@Component({
  selector: 'app-calendario-lotacao-header',
  imports: [MatDatepickerModule],
  template: `
    <mat-calendar-header></mat-calendar-header>
    <div class="calendario-legenda">
      <span class="calendario-indisponivel" aria-hidden="true"></span>
      <span>Datas riscadas estão indisponíveis.</span>
    </div>
    <div class="calendario-status" role="status" aria-live="polite">
      @if (estado() === 'carregando' || estado() === 'inicial') {
        Consultando vagas…
      } @else if (estado() === 'erro') {
        Não foi possível consultar as vagas.
      } @else {
        Escolha uma data disponível.
      }
    </div>
    @if (estado() === 'erro') {
      <button type="button" class="calendario-retry" (click)="tentarNovamente()">Tentar novamente</button>
    }
  `,
  styles: [`
    .calendario-legenda { display:flex; align-items:center; gap:8px; margin:0 16px; padding:0 0 6px; font-size:12px; line-height:1.4; }
    .calendario-indisponivel { width:16px; height:16px; flex:0 0 16px; border:1px solid currentColor; border-radius:50%; position:relative; opacity:.75; }
    .calendario-indisponivel::after { content:''; position:absolute; top:7px; left:2px; right:2px; border-top:1px solid currentColor; transform:rotate(-45deg); }
    .calendario-status { margin:0 16px 8px; font-size:12px; line-height:1.4; min-height:17px; }
    .calendario-retry { display:block; min-height:44px; margin:0 16px 8px; padding:6px 12px; border:1px solid currentColor; border-radius:6px; font:inherit; color:inherit; background:transparent; cursor:pointer; }
    .calendario-retry:focus-visible { outline:2px solid currentColor; outline-offset:2px; }
  `],
})
export class CalendarioLotacaoHeader implements OnInit {
  private readonly calendario = inject<MatCalendar<Date>>(MatCalendar);
  private readonly canal = inject(CalendarioLotacao);
  private readonly destroyRef = inject(DestroyRef);
  readonly estado = this.canal.estado.asReadonly();

  tentarNovamente() {
    this.canal.mes.next(this.calendario.activeDate);
  }

  ngOnInit() {
    this.calendario.stateChanges.pipe(
      startWith(undefined),
      map(() => this.calendario.activeDate),
      distinctUntilChanged((a, b) => a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth()),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe(data => queueMicrotask(() => {
      if (!this.destroyRef.destroyed) this.canal.mes.next(data);
    }));
    this.canal.atualizar.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.calendario.updateTodaysDate());
  }
}

@Component({
  selector: "app-agendamento",
  imports: [
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatDatepickerModule,
    MatNativeDateModule,
    MatButtonModule,
    MatSnackBarModule,
    MatTabsModule,
    MatIconModule,
    MatDividerModule,
    CommonModule,
    CartaoFidelidadeComponent,
  ],
  templateUrl: "./agendamento.html",
  styleUrls: ["./agendamento.css", "./agendamento-jornada.css"],
  changeDetection: ChangeDetectionStrategy.Eager,
  providers: [CalendarioLotacao, { provide: MAT_DATE_LOCALE, useValue: "pt-BR" }],
})
export class Agendamento {
  form: FormGroup;
  @ViewChild(FormGroupDirective) private formDirective?: FormGroupDirective;
  @ViewChild("reservaConfirmada")
  private reservaConfirmada?: ElementRef<HTMLElement>;
  private injector = inject(Injector);
  horariosDisponiveis: string[] = [];
  diasExcecao: Set<string> = new Set();
  diasBloqueados: Set<string> = new Set();
  readonly cabecalhoCalendario = CalendarioLotacaoHeader;
  private readonly canalLotacao = inject(CalendarioLotacao);
  private consultaLotacao?: Subscription;
  private diasSemHorarios = new Set<string>();
  private mesConsultado: string | null = null;
  private calendarioAberto = false;
  carregandoLotacao = false;
  erroLotacao = false;
  readonly classeLotacao: MatCalendarCellClassFunction<Date> = (data, view) =>
    view === 'month' && this.formatarData(data) >= this.formatarData(this.hoje)
      && (!this.dataBaseValida(data) || this.diasSemHorarios.has(this.formatarData(data)))
      ? 'dia-sem-horarios' : '';

  filtroDataFn: (data: Date | null) => boolean = () => true;
  servicos: Servico[] = [];
  barbeiros: Barbeiro[] = [];
  carregandoCatalogo = true;
  carregandoHorarios = false;
  enviando = false;
  erroCatalogo = false;
  erroHorarios = false;
  readonly cartaoAtivo = CARTAO_FIDELIDADE_ATIVO;
  cartaoIndisponivel = false;
  cartaoVisivel = false;
  nomeClienteCartao = "";
  cartaoFidelidade: CartaoFidelidade | null = null;
  carregandoCartao = false;
  private tokenCartao: string | null = null;
  private consultaCartao?: Subscription;
  readonly chaveCartao = "alquimista.cartao.sessao.v1";

  private restaurarCartao(): void {
    const tokenLink = new URLSearchParams(window.location.hash.slice(1)).get("cartao");
    if (!this.cartaoAtivo) {
      if (tokenLink) {
        window.history.replaceState(window.history.state, "", window.location.pathname + window.location.search);
        this.cartaoIndisponivel = true;
        this.rolarParaResultado();
      }
      return;
    }
    if (tokenLink) {
      window.history.replaceState(window.history.state, "", window.location.pathname + window.location.search);
      if (/^[A-Za-z0-9_-]{43}$/.test(tokenLink)) {
        this.tokenCartao = tokenLink;
        try { sessionStorage.setItem(this.chaveCartao, tokenLink); } catch { /* sessão em memória */ }
        this.carregarCartao();
        this.rolarParaResultado();
      }
    } else {
      try { this.tokenCartao = sessionStorage.getItem(this.chaveCartao); } catch { /* sessão em memória */ }
      if (this.tokenCartao) this.carregarCartao();
    }
  }

  carregarCartao(telefoneReserva?: string): void {
    if (!this.cartaoAtivo) return;
    this.consultaCartao?.unsubscribe();
    this.cartaoVisivel = true;
    this.cartaoFidelidade = null;
    this.carregandoCartao = false;
    if (!this.tokenCartao) return;
    this.carregandoCartao = true;
    this.consultaCartao = this.agendamentoService.consultarCartao(this.tokenCartao, telefoneReserva)
      .pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
        next: cartao => { this.cartaoFidelidade = cartao; this.carregandoCartao = false; this.cdr.markForCheck(); },
        error: () => { this.cartaoFidelidade = null; this.carregandoCartao = false; this.cdr.markForCheck(); }
      });
  }

  ocultarCartao(): void {
    this.consultaCartao?.unsubscribe();
    this.tokenCartao = null;
    this.cartaoFidelidade = null;
    this.cartaoVisivel = false;
    this.nomeClienteCartao = "";
    this.carregandoCartao = false;
    try { sessionStorage.removeItem(this.chaveCartao); } catch { /* sessão em memória */ }
  }

  readonly chaveReservas = "alquimista.reservas.v1";
  reservasSalvas: ReservaLocal[] = [];
  armazenamentoDisponivel = true;
  get ultimaReserva(): ReservaLocal | null {
    return this.reservasSalvas[0] ?? null;
  }

  private expiraEm(reserva: ReservaLocal): number {
    return (
      Date.parse(this.formatarData(reserva.data) + "T00:00:00-03:00") +
      2 * 86400000
    );
  }

  private restaurarReservas() {
    try {
      const bruto = localStorage.getItem(this.chaveReservas);
      if (!bruto) return;
      let registros: unknown;
      try {
        registros = JSON.parse(bruto);
      } catch {
        registros = null;
      }
      if (!Array.isArray(registros)) {
        localStorage.removeItem(this.chaveReservas);
        return;
      }
      const agora = Date.now();
      this.reservasSalvas = registros.flatMap((r): ReservaLocal[] => {
        if (
          !r ||
          typeof r.profissional !== "string" ||
          typeof r.servico !== "string" ||
          typeof r.data !== "string" ||
          !/^\d{4}-\d{2}-\d{2}$/.test(r.data) ||
          typeof r.horario !== "string" ||
          !/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(r.horario)
        )
          return [];
        const data = new Date(r.data + "T00:00:00");
        if (
          !Number.isFinite(data.getTime()) ||
          this.formatarData(data) !== r.data
        )
          return [];
        const reserva = {
          profissional: r.profissional,
          servico: r.servico,
          data,
          horario: r.horario,
          duracaoMinutos:
            Number.isInteger(r.duracaoMinutos) &&
            r.duracaoMinutos > 0 &&
            r.duracaoMinutos <= 660
              ? r.duracaoMinutos
              : 30,
        };
        return this.expiraEm(reserva) > agora ? [reserva] : [];
      });
      if (this.reservasSalvas.length !== registros.length)
        this.persistirReservas();
    } catch {
      this.armazenamentoDisponivel = false;
    }
  }

  private persistirReservas() {
    try {
      if (this.reservasSalvas.length) {
        localStorage.setItem(
          this.chaveReservas,
          JSON.stringify(
            this.reservasSalvas.map((r) => ({
              profissional: r.profissional,
              servico: r.servico,
              data: this.formatarData(r.data),
              horario: r.horario,
              duracaoMinutos: r.duracaoMinutos,
            })),
          ),
        );
      } else localStorage.removeItem(this.chaveReservas);
      this.armazenamentoDisponivel = true;
    } catch {
      this.armazenamentoDisponivel = false;
    }
  }

  private limparReservasExpiradas() {
    const agora = Date.now();
    const validas = this.reservasSalvas.filter((r) => this.expiraEm(r) > agora);
    if (validas.length !== this.reservasSalvas.length) {
      this.reservasSalvas = validas;
      this.persistirReservas();
      this.cdr.markForCheck();
    }
  }

  removerComprovante(reserva: ReservaLocal) {
    this.reservasSalvas = this.reservasSalvas.filter((r) => r !== reserva);
    this.persistirReservas();
  }
  calendarioPronto = false;
  readonly hoje = new Date();
  private consultaCatalogo?: Subscription;
  private consultaHorarios?: Subscription;
  private consultaCalendario?: Subscription;
  private destroyRef = inject(DestroyRef);
  activeTab: number = 0;
  readonly enderecoComercial =
    inject(DOCUMENT)
      .querySelector('meta[name="alquimista-business-address"]')
      ?.getAttribute("content")
      ?.trim() || null;
  catalogoExpandido = false;
  readonly limiteCatalogo = 4;
  get catalogoProfissional(): Servico[] {
    const id = this.form?.get("barbeiroId")?.value;
    if (!id && this.barbeiros.length > 1) return [];
    const escolhido = id || this.barbeiros[0]?.id;
    return this.servicos.filter(s => s.barbeiroId == null || s.barbeiroId === escolhido);
  }

  get servicosVisiveis(): Servico[] {
    if (this.catalogoExpandido) return this.catalogoProfissional;
    const iniciais = this.catalogoProfissional.slice(0, this.limiteCatalogo);
    const selecionado = this.servicoSelecionado;
    return selecionado && !iniciais.includes(selecionado)
      ? [...iniciais.slice(0, this.limiteCatalogo - 1), selecionado]
      : iniciais;
  }

  nomeExibicao(servico: Servico): string {
    return servico.nome.replace(/\s*\(a partir(?: de)?\)\s*$/i, "");
  }

  readonly turnos = [
    { nome: "Manhã", inicio: 0, fim: 12 },
    { nome: "Tarde", inicio: 12, fim: 18 },
    { nome: "Noite", inicio: 18, fim: 24 },
  ];

  private rolagemInicioPendente = false;

  iniciarAgendamento() {
    if (this.activeTab === 0) {
      this.rolarParaInicio();
      return;
    }
    this.rolagemInicioPendente = true;
    this.activeTab = 0;
  }

  concluirAnimacaoAbas() {
    if (!this.rolagemInicioPendente) return;
    this.rolagemInicioPendente = false;
    if (this.activeTab === 0) this.rolarParaInicio();
  }

  private rolarParaResultado(): void {
    afterNextRender(() => {
      const destino = this.reservaConfirmada?.nativeElement;
      if (!destino) return;
      destino.focus({ preventScroll: true });
      destino.scrollIntoView?.({
        block: "start",
        behavior: window.matchMedia?.("(prefers-reduced-motion: reduce)")?.matches ? "instant" : "smooth",
      });
    }, { injector: this.injector });
  }

  private rolarParaInicio() {
    const titulo = this.bookingTitle?.nativeElement;
    if (!titulo) return;
    titulo.focus({ preventScroll: true });
    titulo.scrollIntoView({
      block: "start",
      behavior: window.matchMedia?.("(prefers-reduced-motion: reduce)")?.matches
        ? "instant"
        : "smooth",
    });
  }

  @ViewChild("bookingTitle") private bookingTitle?: ElementRef<HTMLElement>;
  @ViewChild("dadosClienteTitle") private dadosClienteTitle?: ElementRef<HTMLElement>;
  @ViewChild("horariosTitle") private horariosTitle?: ElementRef<HTMLElement>;
  private dataEscolhidaParaRolagem: string | null = null;

  registrarEscolhaData(data: Date | null) {
    this.dataEscolhidaParaRolagem = data && this.filtroDataFn(data)
      && this.form.get("servicoId")?.value && this.form.get("barbeiroId")?.value
      ? this.formatarData(data) : null;
  }

  rolarParaHorariosAposCalendario() {
    const dataEscolhida = this.dataEscolhidaParaRolagem;
    this.dataEscolhidaParaRolagem = null;
    if (!dataEscolhida) return;
    // Aguarde o fechamento do overlay e a restauração de foco do calendário.
    requestAnimationFrame(() => {
      if (this.destroyRef.destroyed || this.activeTab !== 0 || this.enviando) return;
      const data = this.form.get("data")?.value;
      const alvo = this.horariosTitle?.nativeElement;
      if (!data || this.formatarData(data) !== dataEscolhida || !this.filtroDataFn(data) || !alvo) return;
      alvo.focus({ preventScroll: true });
      alvo.scrollIntoView({
        block: "start",
        behavior: window.matchMedia?.("(prefers-reduced-motion: reduce)")?.matches ? "instant" : "smooth",
      });
    });
  }

  selecionarServico(id: number | undefined) {
    if (
      !id ||
      this.enviando ||
      this.carregandoCatalogo ||
      !this.catalogoProfissional.some((s) => s.id === id)
    )
      return;
    if (
      this.barbeiros.length === 1 &&
      this.barbeiros[0].id &&
      !this.form.get("barbeiroId")?.value
    )
      this.form.get("barbeiroId")?.setValue(this.barbeiros[0].id);
    if (this.form.get("servicoId")?.value !== id)
      this.form.get("servicoId")?.setValue(id);
  }

  formatarDuracao(minutos: number): string {
    return duracaoLegivel(minutos);
  }

  horarioFim(horario: string, minutos: number): string {
    return calcularFim(horario, minutos);
  }

  precoInicial(servico: Servico): boolean {
    return /a partir/i.test(servico.nome);
  }

  horariosTurno(inicio: number, fim: number): string[] {
    return filtrarTurno(this.horariosDisponiveis, inicio, fim);
  }

  get mensagemHorarios(): string {
    if (this.carregandoCatalogo) return "Aguarde o carregamento dos serviços.";
    if (!this.form.get("servicoId")?.value)
      return "Escolha um serviço para consultar os horários.";
    if (!this.form.get("barbeiroId")?.value) return "Escolha um profissional.";
    if (!this.calendarioPronto) return "Carregando calendário…";
    if (!this.form.get("data")?.value)
      return "Selecione a data para consultar os horários.";
    if (this.carregandoHorarios) return "Consultando horários disponíveis…";
    if (this.erroHorarios) return "";
    if (this.diasSemHorarios.has(this.formatarData(this.form.get("data")?.value)))
      return "Agenda sem horários para este serviço e profissional nesta data. Escolha outro dia.";
    if (!this.dataBaseValida(this.form.get("data")?.value))
      return "Esta data não está disponível. Escolha outra.";
    if (!this.horariosDisponiveis.length)
      return "Agenda sem horários para este serviço e profissional nesta data. Escolha outro dia.";
    return this.form.get("horario")?.value
      ? "Horário selecionado."
      : "Selecione um dos horários disponíveis.";
  }

  selecionarHorario(horario: string) {
    if (
      this.enviando ||
      this.carregandoHorarios ||
      !this.horariosDisponiveis.includes(horario)
    )
      return;

    this.form.get("horario")?.setValue(horario);

    // A seção já está renderizada: não é necessário aguardar outra renderização.
    const titulo = this.dadosClienteTitle?.nativeElement;
    if (this.activeTab !== 0 || !titulo) return;
    // Move o foco para a seção, sem abrir automaticamente o teclado.
    titulo.focus({ preventScroll: true });
    titulo.scrollIntoView?.({
      block: "start",
      behavior: window.matchMedia?.("(prefers-reduced-motion: reduce)")?.matches
        ? "instant"
        : "smooth",
    });
  }

  baixarCalendario(r: ReservaLocal | null = this.ultimaReserva) {
    if (!r) return;
    const inicio = new Date(
      this.formatarData(r.data) + "T" + r.horario + ":00-03:00",
    );
    const fim = new Date(inicio.getTime() + r.duracaoMinutos * 60000);
    const utc = (d: Date) =>
      d
        .toISOString()
        .replace(/[-:]/g, "")
        .replace(/\.\d+Z$/, "Z");
    const escape = (v: string) =>
      v
        .replace(/\\/g, "\\\\")
        .replace(/[\r\n]+/g, "\\n")
        .replace(/[,;]/g, (x) => "\\" + x);
    const conteudo = [
      "BEGIN:VCALENDAR",
      "VERSION:2.0",
      "PRODID:-//Alquimista//Agendamento//PT-BR",
      "BEGIN:VEVENT",
      "UID:" + crypto.randomUUID() + "@alquimista",
      "DTSTAMP:" + utc(new Date()),
      "DTSTART:" + utc(inicio),
      "DTEND:" + utc(fim),
      "SUMMARY:" + escape("Alquimista Barbearia - " + r.servico),
      "DESCRIPTION:" + escape("Atendimento com " + r.profissional + ". Confira alterações com a barbearia."),
      "BEGIN:VALARM",
      "TRIGGER:-P1D",
      "ACTION:DISPLAY",
      "DESCRIPTION:Lembrete de agendamento na Alquimista Barbearia",
      "END:VALARM",
      "END:VEVENT",
      "END:VCALENDAR",
      "",
    ].join("\r\n");
    const url = URL.createObjectURL(
      new Blob([conteudo], { type: "text/calendar;charset=utf-8" }),
    );
    const a = document.createElement("a");
    a.href = url;
    a.download = "agendamento-alquimista.ics";
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
  linkComprovante(r: ReservaLocal) {
    return linkConfirmacaoWhatsApp(this.whatsappUrl, this.textoComprovante(r));
  }

  private textoComprovante(r: ReservaLocal): string {
    return mensagemComprovante(r.servico,r.profissional,this.formatarData(r.data).split('-').reverse().join('/'),r.horario);
  }

  async copiarComprovante(r: ReservaLocal) {
    try {
      await navigator.clipboard.writeText(this.textoComprovante(r));
      this.snackBar.open('Detalhes copiados. Cole a mensagem no WhatsApp.', 'OK', {duration:4000});
    } catch {
      this.snackBar.open('Não foi possível copiar. Consulte os dados deste comprovante.', 'OK', {duration:4000});
    }
  }

  private themeService = inject(ThemeService);
  readonly mapsUrl = this.lerLocalizacao(inject(DOCUMENT));
  readonly mapsEmbedUrl = this.lerMapaIncorporado(
    inject(DOCUMENT),
    inject(DomSanitizer),
  );
  readonly resumoAvaliacoes = this.lerResumoAvaliacoes(inject(DOCUMENT));
  readonly whatsappUrl = this.lerWhatsApp(inject(DOCUMENT));

  private lerResumoAvaliacoes(
    doc: Document,
  ): { nota: number; quantidade: number; data: string } | null {
    const valor =
      doc
        .querySelector('meta[name="alquimista-maps-reviews-summary"]')
        ?.getAttribute("content")
        ?.trim() ?? "";
    const match =
      /^(0(?:\.\d)?|[1-4](?:\.\d)?|5(?:\.0)?)[|]([1-9]\d{0,8})[|](\d{4}-\d{2}-\d{2})$/.exec(
        valor,
      );
    if (
      !this.mapsUrl ||
      !match ||
      Number.isNaN(Date.parse(match[3])) ||
      new Date(match[3]).toISOString().slice(0, 10) !== match[3]
    )
      return null;
    return {
      nota: Number(match[1]),
      quantidade: Number(match[2]),
      data: match[3].split("-").reverse().join("/"),
    };
  }

  private lerMapaIncorporado(
    doc: Document,
    sanitizer: DomSanitizer,
  ): SafeResourceUrl | null {
    const valor = doc
      .querySelector('meta[name="alquimista-maps-embed-url"]')
      ?.getAttribute("content")
      ?.trim();
    if (!this.mapsUrl || !valor) return null;
    try {
      const url = new URL(valor);
      if (
        url.origin !== "https://www.google.com" ||
        url.pathname !== "/maps/embed" ||
        url.username ||
        url.password ||
        url.hash ||
        url.searchParams.getAll("pb").length !== 1 ||
        [...url.searchParams.keys()].some((k) => k !== "pb") ||
        !/^![A-Za-z0-9]/.test(url.searchParams.get("pb") ?? "")
      )
        return null;
      return sanitizer.bypassSecurityTrustResourceUrl(url.href);
    } catch {
      return null;
    }
  }

  private lerWhatsApp(doc: Document): string | null {
    const valor = doc
      .querySelector('meta[name="alquimista-whatsapp-url"]')
      ?.getAttribute("content")
      ?.trim();
    if (!valor) return null;
    try {
      const url = new URL(valor);
      if (url.username || url.password || url.hash) return null;
      const curto =
        url.origin === "https://wa.me" &&
        /^\/(?:55\d{10,11}|message\/[A-Za-z0-9]+)$/.test(url.pathname) &&
        !url.search;
      const compartilhado =
        url.origin === "https://api.whatsapp.com" &&
        url.pathname === "/send/" &&
        /^55\d{10,11}$/.test(url.searchParams.get("phone") ?? "") &&
        [...url.searchParams.keys()].every((k) =>
          ["phone", "text", "type", "app_absent"].includes(k),
        ) &&
        url.searchParams.getAll("phone").length === 1 &&
        !url.searchParams.get("text");
      return curto || compartilhado ? url.href : null;
    } catch {
      return null;
    }
  }

  private lerLocalizacao(doc: Document): string | null {
    const valor = doc
      .querySelector('meta[name="alquimista-maps-url"]')
      ?.getAttribute("content")
      ?.trim();
    if (!valor) return null;
    try {
      const url = new URL(valor);
      return url.origin === "https://maps.app.goo.gl" &&
        /^\/[a-zA-Z0-9]+$/.test(url.pathname) &&
        !url.username &&
        !url.password &&
        !url.search &&
        !url.hash
        ? url.href
        : null;
    } catch {
      return null;
    }
  }

  constructor(
    private fb: FormBuilder,
    private agendamentoService: AgendamentoService,
    private diaDisponivelService: DiaDisponivelService,
    private servicoService: ServicoService,
    private barbeiroService: BarbeiroService,
    private snackBar: MatSnackBar,
    private cdr: ChangeDetectorRef,
  ) {
    this.form = this.fb.group({
      nomeCliente: [
        "",
        [
          Validators.required,
          Validators.maxLength(100),
          Validators.pattern(/.*\S.*/),
        ],
      ],
      telefoneCliente: [
        "",
        [
          Validators.required,
          (control: AbstractControl) => {
            const valor = String(control.value ?? "");
            const digitos = valor.replace(/\D/g, "");
            return /^[0-9()+\s-]+$/.test(valor) &&
              (digitos.length === 10 ||
                digitos.length === 11 ||
                ((digitos.length === 12 || digitos.length === 13) &&
                  digitos.startsWith("55")))
              ? null
              : { telefoneInvalido: true };
          },
        ],
      ],
      frequenciaRetornoDias: [null],
      barbeiroId: ["", Validators.required],
      servicoId: ["", Validators.required],
      data: ["", Validators.required],
      horario: ["", Validators.required],
    });

    this.restaurarReservas();
    this.restaurarCartao();
    const limpar = () => this.limparReservasExpiradas();
    const timer = setInterval(limpar, 60000);
    window.addEventListener("focus", limpar);
    this.destroyRef.onDestroy(() => {
      clearInterval(timer);
      window.removeEventListener("focus", limpar);
    });
    this.carregarCatalogo();
    this.atualizarFiltroData();
    this.canalLotacao.mes.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(mes => this.consultarLotacao(mes));

    this.form
      .get("barbeiroId")
      ?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((barbeiroId) => {
        if (!this.catalogoProfissional.some(s => s.id === this.form.get("servicoId")?.value))
          this.form.patchValue({ servicoId: "" }, { emitEvent: false });
        this.catalogoExpandido = false;
        this.limparLotacao();
        this.consultaCalendario?.unsubscribe();
        this.diasExcecao.clear();
        this.diasBloqueados.clear();
        this.calendarioPronto = false;
        this.form.patchValue({ data: null }, { emitEvent: false });
        this.atualizarFiltroData();
        this.onDataOuBarbeiroChange();

        if (!barbeiroId) return;
        this.consultaCalendario = forkJoin({
          liberacoes: this.diaDisponivelService.listarPorBarbeiro(barbeiroId),
          bloqueios: this.agendamentoService.getDiasBloqueados(barbeiroId),
        })
          .pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe({
            next: ({ liberacoes, bloqueios }) => {
              this.diasExcecao = new Set(liberacoes.map((d) => d.data));
              this.diasBloqueados = new Set(bloqueios);
              this.calendarioPronto = true;
              this.atualizarFiltroData();
              if (this.form.get("data")?.value) this.onDataOuBarbeiroChange();
              this.cdr.markForCheck();
            },
            error: () => {
              // A consulta de horários continua sendo a fonte de verdade.
              this.calendarioPronto = true;
              this.atualizarFiltroData();
              if (this.form.get("data")?.value) this.onDataOuBarbeiroChange();
              this.snackBar.open(
                "Não foi possível carregar o calendário. Consulte os horários por data.",
                "Fechar",
                { duration: 4000 },
              );
              this.cdr.markForCheck();
            },
          });
      });

    this.form
      .get("servicoId")
      ?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => { this.limparLotacao(); this.onDataOuBarbeiroChange(); });
    this.form
      .get("data")
      ?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.onDataOuBarbeiroChange());
  }

  carregarCatalogo() {
    if (this.enviando) return;
    this.consultaCatalogo?.unsubscribe();
    this.carregandoCatalogo = true;
    this.erroCatalogo = false;
    this.consultaCatalogo = forkJoin({
      barbeiros: this.barbeiroService.listarAtivos(),
      servicos: this.servicoService.listarAtivos(),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ barbeiros, servicos }) => {
          this.barbeiros = barbeiros;
          this.servicos = servicos;
          this.carregandoCatalogo = false;
          this.cdr.markForCheck();
        },
        error: () => {
          this.erroCatalogo = true;
          this.carregandoCatalogo = false;
          this.cdr.markForCheck();
        },
      });
  }

  get servicoSelecionado(): Servico | undefined {
    return this.catalogoProfissional.find(
      (s) => s.id === this.form.get("servicoId")?.value,
    );
  }

  get profissionalSelecionado(): Barbeiro | undefined {
    return this.barbeiros.find(
      (b) => b.id === this.form.get("barbeiroId")?.value,
    );
  }

  get prontoParaReservar(): boolean {
    return (
      !this.enviando &&
      !this.carregandoCatalogo &&
      !this.erroCatalogo &&
      !this.carregandoHorarios &&
      this.form.valid &&
      this.filtroDataFn(this.form.get("data")?.value) &&
      !!this.servicoSelecionado &&
      this.horariosDisponiveis.includes(this.form.get("horario")?.value)
    );
  }

  get temaEscuro(): boolean {
    return this.themeService.darkMode;
  }

  toggleTema() {
    this.themeService.toggle();
  }

  private dataBaseValida(data: Date | null): boolean {
    if (!data || !this.calendarioPronto) return false;
    const dataISO = this.formatarData(data);
    if (dataISO < this.formatarData(this.hoje) || this.diasBloqueados.has(dataISO)) return false;
    return data.getDay() !== 0 || this.diasExcecao.has(dataISO);
  }

  private atualizarFiltroData() {
    this.filtroDataFn = (data: Date | null): boolean => {
      if (!data || !this.dataBaseValida(data)) return false;
      const iso = this.formatarData(data);
      // Enquanto o calendário está aberto, somente um mês confirmado pode ser escolhido.
      if (this.calendarioAberto && this.mesConsultado !== iso.slice(0, 7)) return false;
      return !this.diasSemHorarios.has(iso);
    };
  }

  abrirCalendario() {
    this.calendarioAberto = true;
    this.limparLotacao();
    this.canalLotacao.atualizar.next();
  }

  fecharCalendario() {
    this.calendarioAberto = false;
    this.form.get("data")?.updateValueAndValidity({ emitEvent: false });
    this.rolarParaHorariosAposCalendario();
  }

  limparLotacao() {
    this.consultaLotacao?.unsubscribe();
    this.consultaLotacao = undefined;
    this.diasSemHorarios.clear();
    this.mesConsultado = null;
    this.carregandoLotacao = false;
    this.erroLotacao = false;
    this.canalLotacao.estado.set("inicial");
  }

  consultarLotacao(mes: Date) {
    this.limparLotacao();
    const { barbeiroId, servicoId } = this.form.getRawValue();
    if (!barbeiroId || !servicoId || !this.servicoSelecionado) return;
    const inicio = this.formatarData(new Date(mes.getFullYear(), mes.getMonth(), 1));
    const fim = this.formatarData(new Date(mes.getFullYear(), mes.getMonth() + 1, 0));
    this.carregandoLotacao = true;
    this.canalLotacao.estado.set("carregando");
    this.canalLotacao.atualizar.next();
    this.consultaLotacao = this.agendamentoService.getDiasSemHorarios(inicio, fim, barbeiroId, servicoId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: dias => {
          this.diasSemHorarios = new Set(dias);
          this.mesConsultado = inicio.slice(0, 7);
          this.carregandoLotacao = false;
          this.canalLotacao.estado.set("pronto");
          const selecionada = this.form.get("data")?.value;
          if (selecionada && this.diasSemHorarios.has(this.formatarData(selecionada))) {
            // A vaga pode ter acabado desde a escolha anterior.
            this.consultaHorarios?.unsubscribe();
            this.horariosDisponiveis = [];
            this.carregandoHorarios = false;
            this.form.patchValue({ horario: "" }, { emitEvent: false });
          }
          this.form.get("data")?.updateValueAndValidity({ emitEvent: false });
          this.canalLotacao.atualizar.next();
          this.cdr.markForCheck();
        },
        error: () => {
          this.erroLotacao = true;
          this.carregandoLotacao = false;
          this.canalLotacao.estado.set("erro");
          this.canalLotacao.atualizar.next();
          this.cdr.markForCheck();
        },
      });
  }

  onDataOuBarbeiroChange() {
    this.consultaHorarios?.unsubscribe();
    this.horariosDisponiveis = [];
    this.erroHorarios = false;
    this.carregandoHorarios = false;
    this.form.patchValue({ horario: "" }, { emitEvent: false });
    const { data, barbeiroId, servicoId } = this.form.getRawValue();

    if (!barbeiroId || !data || !servicoId || !this.servicoSelecionado || !this.filtroDataFn(data)) return;

    this.carregandoHorarios = true;
    this.consultaHorarios = this.agendamentoService
      .getHorariosDisponiveis(data, barbeiroId, servicoId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (horarios) => {
          this.horariosDisponiveis = horarios;
          this.carregandoHorarios = false;
          this.cdr.markForCheck();
        },
        error: () => {
          this.erroHorarios = true;
          this.carregandoHorarios = false;
          this.cdr.markForCheck();
        },
      });
  }

  horariosManha(): string[] {
    return this.horariosDisponiveis.filter(
      (h) => parseInt(h.split(":")[0]) < 12,
    );
  }

  horariosTarde(): string[] {
    return this.horariosDisponiveis.filter((h) => {
      const hora = parseInt(h.split(":")[0]);
      return hora >= 12 && hora < 18;
    });
  }

  horariosNoite(): string[] {
    return this.horariosDisponiveis.filter(
      (h) => parseInt(h.split(":")[0]) >= 18,
    );
  }

  confirmar() {
    if (this.enviando) return;
    if (
      this.carregandoCatalogo ||
      this.erroCatalogo ||
      this.form.invalid ||
      !this.filtroDataFn(this.form.get("data")?.value) ||
      this.carregandoHorarios ||
      !this.horariosDisponiveis.includes(this.form.value.horario)
    ) {
      this.form.markAllAsTouched();
      this.snackBar.open("Preencha todos os campos!", "Fechar", {
        duration: 3000,
      });
      return;
    }

    const {
      nomeCliente,
      telefoneCliente,
      frequenciaRetornoDias,
      barbeiroId,
      servicoId,
      data,
      horario,
    } = this.form.value;

    const dataHora = `${this.formatarData(data)}T${horario.substring(0, 5)}:00`;

    const payload = {
      nomeCliente: nomeCliente.trim(),
      telefoneCliente: telefoneCliente.trim(),
      ...(frequenciaRetornoDias == null ? {} : { frequenciaRetornoDias }),
      barbeiroId,
      servicoId,
      dataHora,
    };

    const resumo = {
      profissional:
        this.profissionalSelecionado?.nome ?? "Profissional selecionado",
      servico: this.servicoSelecionado?.nome ?? "Serviço selecionado",
      data: new Date(data),
      horario: horario.substring(0, 5),
      duracaoMinutos: this.servicoSelecionado?.duracaoMinutos ?? 30,
    };
    this.enviando = true;
    this.form.disable({ emitEvent: false });
    this.agendamentoService
      .criar(payload)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (resposta) => {
          // A API devolve a duração efetivamente persistida, não apenas a exibida.
          resumo.duracaoMinutos =
            Number.isInteger(resposta?.duracaoMinutos) &&
            resposta.duracaoMinutos > 0 &&
            resposta.duracaoMinutos <= 660
              ? resposta.duracaoMinutos
              : 30;
          this.snackBar.open(
            "Agendamento realizado com sucesso! ✅",
            "Fechar",
            {
              duration: 4000,
            },
          );

          this.limparReservasExpiradas();
          this.reservasSalvas = [resumo, ...this.reservasSalvas];
          this.persistirReservas();
          // Falhar na consulta do cartão nunca invalida a reserva já confirmada.
          // Nome apenas em memória, capturado antes de limpar o formulário.
          if (this.cartaoAtivo) {
            this.nomeClienteCartao = payload.nomeCliente;
            this.carregarCartao(payload.telefoneCliente);
          }
          this.enviando = false;
          this.form.enable({ emitEvent: false });
          if (this.formDirective) this.formDirective.resetForm();
          else this.form.reset();
          this.cdr.markForCheck();
          this.rolarParaResultado();
        },
        error: (err) => {
          this.enviando = false;
          this.form.enable({ emitEvent: false });
          const mensagem = [0, 500, 502, 503, 504].includes(err.status)
            ? "Não foi possível confirmar o resultado da reserva. Consulte a barbearia antes de reservar outro horário."
            : (err.error?.erro ?? "Erro ao agendar. Tente novamente.");

          this.snackBar.open(mensagem, "Fechar", {
            duration: 4000,
          });

          this.onDataOuBarbeiroChange();
          this.cdr.markForCheck();
        },
      });
  }

  private formatarData(data: Date): string {
    return dataLocalISO(data);
  }
}
