package in.vaibbhubb.workout;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
public final class CaptureProvider extends ContentProvider {
    static final Uri CAPTURE_URI=Uri.parse("content://in.vaibbhubb.workout.capture/photo");
    static final String FILE="meal-capture.jpg";
    @Override public boolean onCreate(){return true;}
    private File file(Uri u) throws FileNotFoundException {
        if(!CAPTURE_URI.equals(u)) throw new FileNotFoundException("Invalid capture URI");
        return new File(getContext().getCacheDir(),FILE);
    }
    @Override public String getType(Uri u){return CAPTURE_URI.equals(u)?"image/jpeg":null;}
    @Override public Cursor query(Uri u,String[] cols,String s,String[] args,String order){
        if(!CAPTURE_URI.equals(u)) return null;
        String[] fields=cols==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:cols;
        MatrixCursor c=new MatrixCursor(fields); Object[] row=new Object[fields.length];
        for(int i=0;i<fields.length;i++){
            if(OpenableColumns.DISPLAY_NAME.equals(fields[i]))row[i]=FILE;
            if(OpenableColumns.SIZE.equals(fields[i]))row[i]=new File(getContext().getCacheDir(),FILE).length();
        }
        c.addRow(row); return c;
    }
    @Override public ParcelFileDescriptor openFile(Uri u,String mode) throws FileNotFoundException {
        int flags;
        if("r".equals(mode)) flags=ParcelFileDescriptor.MODE_READ_ONLY;
        else if("w".equals(mode)||"wt".equals(mode)||"rw".equals(mode)||"rwt".equals(mode))
            flags=ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE |
                  (mode.endsWith("t")?ParcelFileDescriptor.MODE_TRUNCATE:0);
        else throw new FileNotFoundException("Invalid capture access");
        return ParcelFileDescriptor.open(file(u),flags);
    }
    @Override public Uri insert(Uri u,ContentValues c){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues c,String s,String[] a){throw new UnsupportedOperationException();}
}
