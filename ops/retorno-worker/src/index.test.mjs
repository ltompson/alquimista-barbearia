import { test } from 'node:test';
import assert from 'node:assert/strict';
import { dispararRetornos } from './index.mjs';

const env = { RETURN_JOB_TOKEN: 'a'.repeat(64), RETURN_JOB_URL: 'https://alquimista-barbearia-api.onrender.com/api/jobs/retornos' };
const pausa = async () => {};
test('job usa somente endpoint fixo e não expõe token em URL', async () => {
  let chamadas = 0;
  await dispararRetornos(env, async (url, init) => {
    chamadas++;
    assert.equal(url, env.RETURN_JOB_URL);
    assert.equal(init.method, 'POST');
    assert.equal(init.headers['X-Return-Job-Token'], env.RETURN_JOB_TOKEN);
    assert.equal(init.redirect, 'error');
    return {status:204};
  }, pausa);
  assert.equal(chamadas,1);
});
test('falha transitória permite uma repetição', async () => {
  let chamadas = 0;
  await dispararRetornos(env, async () => ({status: ++chamadas === 1 ? 503 : 204}), pausa);
  assert.equal(chamadas,2);
});
test('segredo ausente, destino diferente e recusa não causam novas chamadas', async () => {
  let chamadas = 0;
  const fetcher = async () => {chamadas++; return {status:403}};
  await assert.rejects(dispararRetornos({...env,RETURN_JOB_TOKEN:''},fetcher,pausa));
  await assert.rejects(dispararRetornos({...env,RETURN_JOB_URL:'https://example.org'},fetcher,pausa));
  assert.equal(chamadas,0);
  await assert.rejects(dispararRetornos(env,fetcher,pausa));
  assert.equal(chamadas,1);
});
test('duas falhas de transporte são limitadas e o erro é genérico', async () => {
  let chamadas = 0;
  await assert.rejects(dispararRetornos(env,async () => {chamadas++;throw new Error('falha simulada')},pausa), /Falha no processamento/);
  assert.equal(chamadas,2);
});
