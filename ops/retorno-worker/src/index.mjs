export async function dispararRetornos(env, fetcher = fetch, pausa = ms => new Promise(resolve => setTimeout(resolve, ms))) {
  const token = env.RETURN_JOB_TOKEN;
  // O Worker não recebe parâmetros externos nem encaminha segredos a destinos arbitrários.
  if (!/^[a-fA-F0-9]{64}$/.test(token ?? '')
      || env.RETURN_JOB_URL !== 'https://alquimista-barbearia-api.onrender.com/api/jobs/retornos') {
    throw new Error('Job de retorno não configurado.');
  }
  for (let tentativa = 0; tentativa < 2; tentativa++) {
    try {
      const resposta = await fetcher(env.RETURN_JOB_URL, {
        method: 'POST',
        headers: { 'X-Return-Job-Token': token },
        redirect: 'error',
        signal: AbortSignal.timeout(120000)
      });
      if (resposta.status === 204) return;
      if (![429, 500, 502, 503, 504].includes(resposta.status)) {
        throw new Error('Job recusado: HTTP ' + resposta.status);
      }
      if (tentativa === 1) throw new Error('Job indisponível: HTTP ' + resposta.status);
    } catch (erro) {
      if (tentativa === 1 || String(erro?.message).startsWith('Job recusado:')) {
        throw new Error('Falha no processamento agendado.');
      }
    }
    await pausa(20000);
  }
}

export default {
  async scheduled(_event, env, ctx) {
    ctx.waitUntil(dispararRetornos(env));
  }
};
