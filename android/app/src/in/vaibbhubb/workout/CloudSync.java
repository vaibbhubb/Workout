package in.vaibbhubb.workout;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;

final class CloudSync {
    private static final String ALIAS="workout-cloud-sync-v1";
    static URI site(String value){return EndpointConfig.siteOrigin(value);}
    static void configure(SharedPreferences prefs,String url,String token)throws Exception{
        URI endpoint=site(url);EndpointConfig.validateCloudToken(token);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        String encrypted=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+
            Base64.encodeToString(c.doFinal(token.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        if(!prefs.edit().remove(PhotoConsent.KEY).putString("sync_site",endpoint.toString()).putString("sync_token",encrypted).commit())
            throw new IllegalStateException("Couldn't save cloud sync settings.");
    }
    static JSONArray run(String origin,String encrypted,JSONArray snapshot)throws Exception{
        URI url=site(origin).resolve("/api/logs");
        String token=readToken(encrypted);
        JSONArray remote=request(url,token,null);
        SyncRecords.decode(remote); // Do not send data to an endpoint responding with non-log data.
        JSONArray pending=SyncRecords.pending(SyncRecords.encode(snapshot),remote);
        for(int i=0;i<pending.length();){
            JSONArray batch=new JSONArray();
            for(int k=0;k<30&&i<pending.length();k++,i++)batch.put(pending.get(i));
            SyncRecords.decode(request(url,token,batch));
        }
        if(pending.length()>0)remote=request(url,token,null);
        if(SyncRecords.pending(SyncRecords.encode(snapshot),remote).length()>0)
            throw new IllegalStateException("Upload unconfirmed • Saved on phone. Tap Sync now.");
        return SyncRecords.decode(remote);
    }
    static String readToken(String encrypted)throws Exception{
        String[] parts=encrypted.split(":",2);
        if(parts.length!=2)throw new IllegalStateException("Set your private sync token again.");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.DEFAULT)));
        String token=new String(c.doFinal(Base64.decode(parts[1],Base64.DEFAULT)),StandardCharsets.UTF_8);
        EndpointConfig.validateCloudToken(token);
        return token;
    }
    private static JSONArray request(URI uri,String token,JSONArray batch)throws Exception{
        HttpsURLConnection con=(HttpsURLConnection)uri.toURL().openConnection();
        try{
            con.setInstanceFollowRedirects(false);con.setUseCaches(false);
            con.setConnectTimeout(10000);con.setReadTimeout(20000);
            con.setRequestMethod(batch==null?"GET":"POST");
            con.setRequestProperty("Authorization","Bearer "+token);
            con.setRequestProperty("Accept","application/json");
            con.setRequestProperty("X-Workout-Record-Format","aggregate-v1");
            if(batch!=null){
                byte[] bytes=new JSONObject().put("records",batch).toString().getBytes(StandardCharsets.UTF_8);
                con.setDoOutput(true);
                con.setRequestProperty("Content-Type","application/json; charset=utf-8");
                con.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream body=con.getOutputStream()){body.write(bytes);}
            }
            int code=con.getResponseCode();
            if(code==401||code==403)throw new IllegalStateException("Cloud sync rejected the access token.");
            if(code==409)throw new IllegalStateException("Cloud sync storage is full. Local entries are unchanged.");
            if(code!=200)throw new IllegalStateException("Cloud sync unavailable (HTTP "+code+"). Your offline log is unchanged.");
            try(InputStream in=con.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int n;
                while((n=in.read(buffer))!=-1){
                    if(out.size()+n>10*1024*1024)throw new IllegalStateException("Cloud history was too large to sync.");
                    out.write(buffer,0,n);
                }
                return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)).getJSONArray("records");
            }
        }finally{con.disconnect();}
    }
    private static SecretKey key()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return gen.generateKey();
    }
}
