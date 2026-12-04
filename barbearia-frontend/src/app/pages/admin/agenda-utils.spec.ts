import { describe, expect, it } from "vitest";
import { diasDoMes, deslocarMes, correspondeAoDia, temReservaAtiva, linkClienteWhatsApp } from "./agenda-utils";
import { dataLocalISO } from "../../utils/datas";

describe("Funções de agenda", () => {
  it("gera fevereiro bissexto e desloca a virada do ano", () => {
    expect(diasDoMes(2024,1).filter(d=>d!==null)).toHaveLength(29);
    expect(deslocarMes(2026,11,1)).toEqual({ano:2027,mes:0});
    expect(deslocarMes(2026,0,-1)).toEqual({ano:2025,mes:11});
  });
  it("compara dias locais e ignora cancelamentos", () => {
    const d=new Date(2026,11,4,9);
    expect(dataLocalISO(d)).toBe("2026-12-04");
    expect(correspondeAoDia(d,2026,11,4)).toBe(true);
    expect(temReservaAtiva([{dataHora:d,status:"CANCELADO"}],2026,11,4)).toBe(false);
    expect(temReservaAtiva([{dataHora:d,status:"AGENDADO"}],2026,11,4)).toBe(true);
  });
  it("normaliza telefones brasileiros e rejeita links", () => {
    expect(linkClienteWhatsApp("(86) 90000-0000")).toBe("https://wa.me/5586900000000");
    expect(linkClienteWhatsApp("+55 86 90000-0000")).toBe("https://wa.me/5586900000000");
    expect(linkClienteWhatsApp("javascript:alert(1)")).toBeNull();
    expect(linkClienteWhatsApp(null)).toBeNull();
  });
});
