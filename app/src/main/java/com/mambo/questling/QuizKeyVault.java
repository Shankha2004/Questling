package com.mambo.questling;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;

final class QuizKeyVault {
    private static final String ALIAS="questling_groq_key_v1";
    private final SharedPreferences prefs;
    QuizKeyVault(Context context){prefs=context.getSharedPreferences("private_ai_config",Context.MODE_PRIVATE);}
    private KeyStore ks() throws Exception {KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);return ks;}
    private SecretKey key(boolean create) throws Exception {
        KeyStore k=ks();
        if(k.containsAlias(ALIAS))return (SecretKey)k.getKey(ALIAS,null);
        if(!create)return null;
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        return gen.generateKey();
    }
    boolean save(String apiKey){
        if(apiKey==null||apiKey.trim().length()<20||apiKey.trim().matches(".*\\s+.*"))return false;
        try{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(true));byte[] e=c.doFinal(apiKey.trim().getBytes(StandardCharsets.UTF_8));
            return prefs.edit().putString("ciphertext",Base64.encodeToString(e,Base64.NO_WRAP)).putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).commit();
        }catch(Exception e){return false;}
    }
    String read(){
        try{
            String text=prefs.getString("ciphertext",null),iv=prefs.getString("iv",null);
            SecretKey k=key(false);if(text==null||iv==null||k==null)return null;
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,k,new GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));
            return new String(c.doFinal(Base64.decode(text,Base64.NO_WRAP)),StandardCharsets.UTF_8);
        }catch(Exception e){return null;}
    }
    void clear(){prefs.edit().clear().commit();try{ks().deleteEntry(ALIAS);}catch(Exception ignored){}}
}
