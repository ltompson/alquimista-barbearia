/** Funções de calendário e contato independentes de Angular e da API. */
export function diasDoMes(ano: number, mes: number): (number | null)[] {
  const primeiroDia = new Date(ano, mes, 1).getDay();
  const totalDias = new Date(ano, mes + 1, 0).getDate();
  return [...Array<null>(primeiroDia).fill(null), ...Array.from({length:totalDias}, (_,i)=>i+1)];
}

export function deslocarMes(ano: number, mes: number, deslocamento: number): {ano:number;mes:number} {
  const data = new Date(ano, mes + deslocamento, 1);
  return {ano:data.getFullYear(),mes:data.getMonth()};
}

export function correspondeAoDia(data: Date | string, ano:number, mes:number, dia:number): boolean {
  const d = new Date(data);
  return d.getDate()===dia && d.getMonth()===mes && d.getFullYear()===ano;
}

export function temReservaAtiva(reservas: readonly {dataHora: Date | string;status:string}[], ano:number, mes:number, dia:number): boolean {
  return reservas.some(ag=>ag.status!=="CANCELADO" && correspondeAoDia(ag.dataHora,ano,mes,dia));
}

export function linkClienteWhatsApp(telefone: string | null | undefined): string | null {
    // Aceita o número nacional ou o internacional brasileiro, sem inferir DDD.
    const valor = String(telefone ?? "").trim();
    if (!/^\+?[\d\s().-]+$/.test(valor)) return null;
    const digits = valor.replace(/\D/g, "");
    const numero = /^55[1-9]\d{9,10}$/.test(digits)
      ? digits
      : !valor.startsWith("+") && /^[1-9]\d{9,10}$/.test(digits)
        ? "55" + digits
        : "";
    return numero ? "https://wa.me/" + numero : null;
  }
