package in.vaibbhubb.workout;
public final class PhotoConsentChecks{
    static void check(boolean valid){if(!valid)throw new AssertionError();}
    public static void main(String[] args){
        String site="https://example.invalid/", dest=site+"estimate",custom="https://custom.invalid/meal";
        check(PhotoConsent.destination("",false,site,true).equals(dest));
        check(PhotoConsent.destination(custom,true,site,true).equals(custom));
        check(PhotoConsent.destination(custom,false,site,true).isEmpty());
        check(PhotoConsent.destination("",false,site,false).isEmpty());
        check(PhotoConsent.destination("http://example.invalid",true,site,true).isEmpty());
        check(!PhotoConsent.enabled("",""));
        PhotoConsent p=new PhotoConsent();
        p.start(dest,"");check(p.finish(true,true).isEmpty());
        p.start(dest,dest);check(p.finish(true,false).isEmpty());
        p.start(dest,dest);check(p.finish(false,true).isEmpty());
        int sent=0;
        for(int i=0;i<3;i++){
            p.start(dest,dest);
            PhotoConsent restored=new PhotoConsent();
            restored.start(p.pending(),dest);p=restored;
            for(int n=0;n<4;n++){
                String approved=p.finish(true,true);
                if(PhotoConsent.allowed(approved,dest,dest))sent++;
            }
            check(sent==i+1);
            check(p.pending().isEmpty());
        }
        check(!PhotoConsent.allowed(dest,custom,custom));
        check(!PhotoConsent.allowed(dest,dest,""));
        check(!PhotoConsent.allowed("",dest,dest));
        System.out.println("Consent, endpoint selection, cancellation, gallery, restore and single-use checks passed");
    }
}
