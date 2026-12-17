package in.vaibbhubb.workout;
import java.math.BigDecimal;
final class InputValues {
    static int whole(String s,int min,int max){
        if(!s.matches("[0-9]{1,5}"))throw new IllegalArgumentException("Enter whole numbers for sets and reps.");
        int n=Integer.parseInt(s);
        if(n<min||n>max)throw new IllegalArgumentException("Enter a whole number from "+min+" to "+max+".");
        return n;
    }
    static String number(String s,int min,int max){
        String normalized=s.trim().replace(',','.');
        if(!normalized.matches("(?:[0-9]{1,6}(?:\\.[0-9]{1,3})?|\\.[0-9]{1,3})"))
            throw new IllegalArgumentException("Enter a valid number (up to three decimal places).");
        BigDecimal n=new BigDecimal(normalized);
        if(n.compareTo(BigDecimal.valueOf(min))<0||n.compareTo(BigDecimal.valueOf(max))>0)
            throw new IllegalArgumentException("Enter a number from "+min+" to "+max+".");
        return n.stripTrailingZeros().toPlainString();
    }
}
