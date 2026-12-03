package com.barbearia.agendamentos.service;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.*;

/** RFC 8291 / RFC 8188 single-record aes128gcm encoding, using JCA primitives. */
final class WebPushEncryption {
    private WebPushEncryption() {}
    static byte[] decode(String value) { return Base64.getUrlDecoder().decode(value); }
    static ECParameterSpec params() throws GeneralSecurityException {
        var p = AlgorithmParameters.getInstance("EC");
        p.init(new ECGenParameterSpec("secp256r1"));
        return p.getParameterSpec(ECParameterSpec.class);
    }
    static PublicKey publicKey(byte[] raw) throws GeneralSecurityException {
        if (raw.length != 65 || raw[0] != 4) throw new InvalidKeyException("Invalid subscription key");
        var x = new BigInteger(1, Arrays.copyOfRange(raw, 1, 33));
        var y = new BigInteger(1, Arrays.copyOfRange(raw, 33, 65));
        var p = params();
        var prime = ((ECFieldFp)p.getCurve().getField()).getP();
        if (x.compareTo(prime)>=0 || y.compareTo(prime)>=0 ||
            !y.multiply(y).mod(prime).equals(x.pow(3).add(p.getCurve().getA().multiply(x)).add(p.getCurve().getB()).mod(prime)))
            throw new InvalidKeyException("Invalid subscription point");
        return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x,y),p));
    }
    static void validate(String key, String auth) {
        try {
            if (key == null || auth == null || key.length()!=87 || auth.length()!=22 || decode(auth).length!=16)
                throw new InvalidKeyException("Invalid subscription");
            publicKey(decode(key));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Chaves de notificação inválidas.");
        }
    }
    static byte[] raw(ECPublicKey key) {
        byte[] out=new byte[65];out[0]=4;
        byte[] x=key.getW().getAffineX().toByteArray(),y=key.getW().getAffineY().toByteArray();
        int nx=Math.min(32,x.length),ny=Math.min(32,y.length);
        System.arraycopy(x,x.length-nx,out,33-nx,nx);
        System.arraycopy(y,y.length-ny,out,65-ny,ny);
        return out;
    }
    static byte[] concat(byte[]... parts) {
        int n=0;for(byte[] p:parts)n+=p.length;
        var b=ByteBuffer.allocate(n);for(byte[] p:parts)b.put(p);return b.array();
    }
    static byte[] hmac(byte[] key,byte[] input) throws GeneralSecurityException {
        var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return mac.doFinal(input);
    }
    static byte[] ascii(String s){return s.getBytes(StandardCharsets.US_ASCII);}
    static byte[] encrypt(String key,String auth,String message) throws GeneralSecurityException {
        validate(key,auth);
        var gen=KeyPairGenerator.getInstance("EC");gen.initialize(new ECGenParameterSpec("secp256r1"));
        var pair=gen.generateKeyPair();byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        return encryptRecord(decode(key),decode(auth),message.getBytes(StandardCharsets.UTF_8),pair.getPrivate(),raw((ECPublicKey)pair.getPublic()),salt);
    }
    static byte[] encryptRecord(byte[] ua,byte[] auth,byte[] plain,PrivateKey sender,byte[] as,byte[] salt) throws GeneralSecurityException {
        if(plain.length>3993 || auth.length!=16 || salt.length!=16)throw new IllegalArgumentException("Invalid push record");
        var agreement=KeyAgreement.getInstance("ECDH");agreement.init(sender);agreement.doPhase(publicKey(ua),true);
        byte[] ikm=hmac(hmac(auth,agreement.generateSecret()),concat(ascii("WebPush: info"),new byte[]{0},ua,as,new byte[]{1}));
        byte[] prk=hmac(salt,ikm);
        byte[] cek=Arrays.copyOf(hmac(prk,concat(ascii("Content-Encoding: aes128gcm"),new byte[]{0,1})),16);
        byte[] nonce=Arrays.copyOf(hmac(prk,concat(ascii("Content-Encoding: nonce"),new byte[]{0,1})),12);
        var cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(cek,"AES"),new GCMParameterSpec(128,nonce));
        return concat(ByteBuffer.allocate(21).put(salt).putInt(4096).put((byte)65).array(),as,cipher.doFinal(concat(plain,new byte[]{2})));
    }
}
