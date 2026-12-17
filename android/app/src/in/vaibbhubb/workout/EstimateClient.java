package in.vaibbhubb.workout;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
final class EstimateClient {
    private static final String ALIAS="workout-estimator-v1";
    static void configure(SharedPreferences prefs,String url,String token) throws Exception{
        URI address=EndpointConfig.endpoint(url); EndpointConfig.validateToken(token);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key());
        String encrypted=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+
            Base64.encodeToString(c.doFinal(token.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        if(!prefs.edit().remove(PhotoConsent.KEY).putString("estimate_endpoint",address.toString()).putString("estimate_token",encrypted).commit())
            throw new IllegalStateException("Couldn't save the connection.");
    }
    static String target(SharedPreferences prefs){
        return PhotoConsent.destination(prefs.getString("estimate_endpoint",""),
            !prefs.getString("estimate_token","").isEmpty(),prefs.getString("sync_site",""),
            !prefs.getString("sync_token","").isEmpty());
    }
    static JSONObject request(SharedPreferences prefs,byte[] jpeg,String dish,String portion,String answer,String approved) throws Exception{
        String target=target(prefs);
        boolean custom=!prefs.getString("estimate_endpoint","").isEmpty();
        String encrypted=prefs.getString(custom?"estimate_token":"sync_token","");
        if(target.isEmpty() || (!approved.isEmpty()&&!PhotoConsent.allowed(approved,target,prefs.getString(PhotoConsent.KEY,""))))
            throw new IllegalStateException("Check your photo settings.");
        if(!custom)return request(EndpointConfig.endpoint(target),CloudSync.readToken(encrypted),jpeg,dish,portion,answer);
        String endpoint=target;
        String[] parts=encrypted.split(":",2);
        if(parts.length!=2)throw new IllegalStateException("Set up the estimator first.");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.DEFAULT)));
        String token=new String(c.doFinal(Base64.decode(parts[1],Base64.DEFAULT)),StandardCharsets.UTF_8);
        return request(EndpointConfig.endpoint(endpoint),token,jpeg,dish,portion,answer);
    }
    private static JSONObject request(URI uri,String token,byte[] jpeg,String dish,String portion,String answer)throws Exception{
        EndpointConfig.validateToken(token);
        if(jpeg==null||jpeg.length==0||jpeg.length>1024*1024)throw new IllegalArgumentException("This photo could not be prepared.");
        JSONObject body=new JSONObject();
        body.put("image_base64",Base64.encodeToString(jpeg,Base64.NO_WRAP));
        if(!dish.trim().isEmpty())body.put("dish",dish);
        if(!portion.trim().isEmpty())body.put("portion",portion);
        if(!answer.trim().isEmpty())body.put("answer",answer);
        byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
        HttpsURLConnection con=(HttpsURLConnection)uri.toURL().openConnection();
        try{
            con.setInstanceFollowRedirects(false);
            con.setRequestMethod("POST");con.setDoOutput(true);con.setConnectTimeout(10000);con.setReadTimeout(35000);
            con.setRequestProperty("Authorization","Bearer "+token);
            con.setRequestProperty("Content-Type","application/json; charset=utf-8");con.setRequestProperty("Accept","application/json");
            con.setFixedLengthStreamingMode(bytes.length);
            try(java.io.OutputStream stream=con.getOutputStream()){stream.write(bytes);}
            int code=con.getResponseCode();
            if(code==401||code==403)throw new IllegalStateException("The estimator rejected the access token.");
            if(code!=200)throw new IllegalStateException("Estimator unavailable (HTTP "+code+"). You can still log manually.");
            try(InputStream in=con.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[4096];int n;
                while((n=in.read(buffer))!=-1){if(out.size()+n>16384)throw new IllegalStateException("Estimator response was too large.");out.write(buffer,0,n);}
                return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
            }
        }finally{con.disconnect();}
    }
    private static SecretKey key() throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
          .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return gen.generateKey();
    }
}
