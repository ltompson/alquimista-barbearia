import { Component, Input, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';
import type { CartaoFidelidade } from '../../services/agendamento';

@Component({
  selector: 'app-cartao-fidelidade',
  imports: [CommonModule],
  templateUrl: './cartao-fidelidade.html',
  styleUrl: './cartao-fidelidade.css',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class CartaoFidelidadeComponent {
  @Input() cartao: CartaoFidelidade | null = null;
  /** O nome vem da reserva recém-confirmada ou do painel autorizado; nunca é obtido por telefone público. */
  @Input() nomeCliente = "";
  @Input() carregando = false;
  readonly posicoes = [1,2,3,4,5,6,7,8,9,10,11];
  get progresso(): number { return Math.min(10, Math.max(0, this.cartao?.carimbos ?? 0)); }
  dataBR(data: string): string {
    return /^\d{4}-\d{2}-\d{2}$/.test(data) ? data.split('-').reverse().join('/') : data;
  }
}
