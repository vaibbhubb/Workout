package in.vaibbhubb.workout;

// Arm only when the camera is launched. Consume before any asynchronous work.
final class PhotoConsent {
    static final String KEY="auto_meal_destination_v1";
    private String pending="";
    static String destination(String custom,boolean customKey,String site,boolean syncKey){
        try{
            if(!custom.isEmpty())return customKey?EndpointConfig.endpoint(custom).toString():"";
            return syncKey&&!site.isEmpty()?EndpointConfig.siteOrigin(site).resolve("/estimate").toString():"";
        }catch(IllegalArgumentException e){return "";}
    }
    static boolean enabled(String target,String consent){
        return !target.isEmpty()&&target.equals(consent);
    }
    void start(String destination,String consent){pending=enabled(destination,consent)?destination:"";}
    String pending(){return pending;}
    String finish(boolean camera,boolean success){
        String target=pending;
        pending="";
        return camera&&success?target:"";
    }
    static boolean allowed(String target,String destination,String consent){
        return enabled(destination,consent)&&destination.equals(target);
    }
}
