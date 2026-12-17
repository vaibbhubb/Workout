package in.vaibbhubb.workout;
public final class LogicChecks {
    static void equal(Object left,Object right){if(!left.equals(right))throw new AssertionError(left+" != "+right);}
    static void rejects(Runnable r){try{r.run();}catch(IllegalArgumentException expected){return;}throw new AssertionError("Accepted invalid input");}
    public static void main(String[] args){
        equal(InputValues.whole("12",1,1000),12);
        rejects(()->InputValues.whole("0",1,1000));
        rejects(()->InputValues.whole("2.2",1,1000));
        equal(InputValues.number("0",0,1000),"0");
        equal(InputValues.number("12,50",0,1000),"12.5");
        equal(InputValues.number("15.125",0,1000),"15.125");
        rejects(()->InputValues.number("NaN",0,1000));
        rejects(()->InputValues.number("Infinity",0,1000));
        rejects(()->InputValues.number("1e3",0,1000));
        rejects(()->InputValues.number("1001",0,1000));
        rejects(()->InputValues.number("-1",0,1000));
        equal(EndpointConfig.endpoint("https://example.com/estimate").getPath(),"/estimate");
        rejects(()->EndpointConfig.endpoint("http://example.com/estimate"));
        rejects(()->EndpointConfig.endpoint("https://user:pass@example.com/estimate"));
        rejects(()->EndpointConfig.endpoint("https://example.com/estimate?secret=abc"));
        rejects(()->EndpointConfig.endpoint("https://example.com/estimate#secret"));
        EndpointConfig.validateCloudToken("fixture word! second. third+ fourth-");
        rejects(()->EndpointConfig.validateCloudToken("too_short_for_cloud"));
        rejects(()->EndpointConfig.validateCloudToken("fixture word! second. third+ fourth-\r\n"));
        EndpointConfig.validateToken("test_token_123456789");
        rejects(()->EndpointConfig.validateToken("invalid\nAuthorization: something"));
        System.out.println("18 input and HTTPS policy checks passed");
    }
}
