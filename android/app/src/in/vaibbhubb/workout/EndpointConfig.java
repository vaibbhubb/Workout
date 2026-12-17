package in.vaibbhubb.workout;
import java.net.URI;
import java.util.regex.Pattern;

final class EndpointConfig {
    static final Pattern TOKEN=Pattern.compile("[ -~]{16,256}");
    static URI endpoint(String value){
        URI uri=URI.create(value.trim());
        if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||
           uri.getRawQuery()!=null||uri.getRawFragment()!=null||uri.getPort()==0||uri.getPort()>65535)
            throw new IllegalArgumentException("Enter an HTTPS endpoint without a username, query or fragment.");
        return uri;
    }
    static URI siteOrigin(String value){
        URI uri=endpoint(value);
        String path=uri.getRawPath();
        if(path!=null&&!path.isEmpty()&&!"/".equals(path))
            throw new IllegalArgumentException("Enter the private website address without a path or query.");
        return URI.create(uri.getScheme()+"://"+uri.getRawAuthority());
    }
    static void validateCloudToken(String value){
        validateToken(value);
        if(value.length()<32)throw new IllegalArgumentException("Use the website passphrase (32–256 characters).");
    }
    static void validateToken(String value){
        if(!TOKEN.matcher(value).matches()) throw new IllegalArgumentException("Enter a private access token (16–256 printable ASCII characters).");
    }
}
