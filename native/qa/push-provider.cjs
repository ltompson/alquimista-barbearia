'use strict';
// Servidor de push fictício: executado APENAS na rede interna de QA.
// Valida VAPID, TTL e corpo vazio sem contactar provedores externos.
const https=require('node:https'),fs=require('node:fs'),crypto=require('node:crypto');
const {publicKey}=crypto.createPublicKey ? {publicKey:process.env.QA_PUSH_PUBLIC} : {};
const key=Buffer.from(publicKey,'base64url');
const verifyKey=crypto.createPublicKey({format:'jwk',key:{kty:'EC',crv:'P-256',x:key.subarray(1,33).toString('base64url'),y:key.subarray(33,65).toString('base64url')}});
let attempts=0;
https.createServer({key:fs.readFileSync('/certs/server.key'),cert:fs.readFileSync('/certs/server.crt')},(req,res)=>{
 let bytes=0;req.on('data',b=>bytes+=b.length);req.on('end',()=>{
  try{
   const m=/^vapid t=([^,]+), k=(.+)$/.exec(req.headers.authorization||'');
   if(!m || m[2]!==publicKey) throw Error('authorization');
   const [h,p,s]=m[1].split('.');const claims=JSON.parse(Buffer.from(p,'base64url'));
   if(!crypto.verify('sha256',Buffer.from(h+'.'+p),{key:verifyKey,dsaEncoding:'ieee-p1363'},Buffer.from(s,'base64url'))) throw Error('signature');
   if(claims.aud!=='https://fcm.googleapis.com'||claims.exp<=Date.now()/1000||claims.exp>Date.now()/1000+86400)throw Error('claims');
   if(req.method!=='POST'||req.headers.ttl!=='3600'||bytes!==0)throw Error('payload');
   if(req.url.endsWith('/gone'))res.writeHead(410);
   else if(req.url.endsWith('/retry')&&attempts++===0)res.writeHead(503);
   else res.writeHead(201);
   console.log('MOCK_VAPID_PASS '+req.url+' '+res.statusCode);
  }catch(e){res.writeHead(400);console.log('MOCK_VAPID_FAIL '+e.message);}
  res.end();
 });
}).listen(443,'0.0.0.0');
