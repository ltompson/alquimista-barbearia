'use strict';
// Servidor de push fictício: executado APENAS na rede interna de QA.
// Valida VAPID, TTL e conteúdo criptografado com chaves públicas de teste da RFC 8291.
const https=require('node:https'),fs=require('node:fs'),crypto=require('node:crypto');
const {publicKey}=crypto.createPublicKey ? {publicKey:process.env.QA_PUSH_PUBLIC} : {};
const key=Buffer.from(publicKey,'base64url');
const verifyKey=crypto.createPublicKey({format:'jwk',key:{kty:'EC',crv:'P-256',x:key.subarray(1,33).toString('base64url'),y:key.subarray(33,65).toString('base64url')}});
// Chaves de exemplo públicas da RFC 8291; somente para homologação.
const ua=Buffer.from('BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4','base64url');
const auth=Buffer.from('BTBZMqHH6r4Tts7J_aSIgg','base64url');
function decrypt(buf){
 const e=crypto.createECDH('prime256v1');e.setPrivateKey(Buffer.from('q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94','base64url'));
 if(buf.length<103||buf.readUInt32BE(16)!==4096||buf[20]!==65)throw Error('encrypted record');
 const as=buf.subarray(21,86),salt=buf.subarray(0,16);
 const ikm=Buffer.from(crypto.hkdfSync('sha256',e.computeSecret(as),auth,Buffer.concat([Buffer.from('WebPush: info\0'),ua,as]),32));
 const cek=crypto.hkdfSync('sha256',ikm,salt,Buffer.from('Content-Encoding: aes128gcm\0'),16);
 const nonce=crypto.hkdfSync('sha256',ikm,salt,Buffer.from('Content-Encoding: nonce\0'),12);
 const d=crypto.createDecipheriv('aes-128-gcm',cek,nonce);d.setAuthTag(buf.subarray(-16));
 const p=Buffer.concat([d.update(buf.subarray(86,-16)),d.final()]);
 if(p[p.length-1]!==2)throw Error('delimiter');
 return p.subarray(0,-1).toString('utf8');
}
let attempts=0;
https.createServer({key:fs.readFileSync('/certs/server.key'),cert:fs.readFileSync('/certs/server.crt')},(req,res)=>{
 const chunks=[];req.on('data',b=>chunks.push(b));req.on('end',()=>{
  try{
   const m=/^vapid t=([^,]+), k=(.+)$/.exec(req.headers.authorization||'');
   if(!m || m[2]!==publicKey) throw Error('authorization');
   const [h,p,s]=m[1].split('.');const claims=JSON.parse(Buffer.from(p,'base64url'));
   if(!crypto.verify('sha256',Buffer.from(h+'.'+p),{key:verifyKey,dsaEncoding:'ieee-p1363'},Buffer.from(s,'base64url'))) throw Error('signature');
   if(claims.aud!=='https://fcm.googleapis.com'||claims.exp<=Date.now()/1000||claims.exp>Date.now()/1000+86400)throw Error('claims');
   if(req.method!=='POST'||req.headers.ttl!=='3600')throw Error('payload');
   const body=Buffer.concat(chunks);
   if(req.url.endsWith('/retorno-a')||req.url.endsWith('/retorno-b')){
     if(req.headers['content-encoding']!=='aes128gcm')throw Error('return encryption missing');
     const plain=decrypt(body);
     if(plain.startsWith('Lembrete de fidelização\n')){
       if(!req.url.endsWith('/retorno-a')||!plain.includes('Cliente Retorno Legado · Completou 25 dias')||plain.includes('119000'))throw Error('milestone scope/content');
       console.log('MOCK_MARCO_PASS '+req.url);
     }else{
       if(!plain.startsWith('Lembrete de retorno\n')||plain.includes('119000'))throw Error('return title/privacy');
       if(req.url.endsWith('/retorno-a')&&(!plain.includes('Cliente Retorno A')||!plain.includes('15 dias')||plain.includes('Cliente Retorno B')))throw Error('return A scope');
       if(req.url.endsWith('/retorno-b')&&(plain.includes('Cliente Retorno')||!plain.includes('30 dias')))throw Error('return B privacy');
       console.log('MOCK_RETORNO_PASS '+req.url);
     }
   }else if(req.url.endsWith('/admin')||req.url.endsWith('/staff')){
     if(req.headers['content-encoding']!=='aes128gcm')throw Error('encrypted content encoding missing');
     const plain=decrypt(body);
     if(plain.startsWith('Notificação de teste\n')){
       if(!plain.includes('Exemplo:')||!plain.includes('10:00–10:45')||plain.includes('Profissional A'))throw Error('test content');
     }else{
       if(!plain.startsWith('Novo agendamento\n')&&!plain.startsWith('Agendamento reagendado\n')&&!plain.startsWith('Agendamento cancelado\n'))throw Error('event title');
       if(!plain.includes('Corte social ou degradê')||!plain.includes('(45 min)')||!/\d{2}\/\d{2}\/\d{4} · \d{2}:\d{2}–\d{2}:\d{2}/.test(plain)||plain.split('\n').length!==3||plain.includes('QA Barbeiro')||plain.includes('QA Outro'))throw Error('booking details');
       if(req.url.endsWith('/admin')&&!plain.includes('Cliente QA'))throw Error('missing opted-in customer');
       if(req.url.endsWith('/staff')&&(plain.includes('Cliente QA')||!plain.startsWith('Novo agendamento\n')||!plain.includes('09:00–09:45')))throw Error('staff recebeu evento fora do esperado');
       if(req.url.endsWith('/admin')&&plain.startsWith('Novo agendamento\n')&&!plain.includes('09:00–09:45'))throw Error('admin recebeu evento alheio');
       if(plain.includes('119000'))throw Error('phone exposed');
     }
     console.log('MOCK_ENCRYPTED_PASS '+req.url);
   }else if(body.length)throw Error('legacy subscription payload');
   if(req.url.endsWith('/gone'))res.writeHead(410);
   else if(req.url.endsWith('/retry')&&attempts++===0)res.writeHead(503);
   else res.writeHead(201);
   console.log('MOCK_VAPID_PASS '+req.url+' '+res.statusCode);
  }catch(e){res.writeHead(400);console.log('MOCK_VAPID_FAIL '+e.message);}
  res.end();
 });
}).listen(443,'0.0.0.0');
