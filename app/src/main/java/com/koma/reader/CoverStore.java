package com.koma.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.AtomicFile;
import android.util.LruCache;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

final class CoverStore {
    private final Context context;
    private final File customDirectory;
    private final LruCache<String,Bitmap> memory=new LruCache<String,Bitmap>(12*1024*1024){
        @Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    CoverStore(Context c){
        context=c.getApplicationContext();
        customDirectory=new File(c.getFilesDir(),"custom-covers");
    }

    Bitmap cached(Library.Manga manga){return memory.get(shelfKey(manga));}

    Bitmap cover(Library.Manga manga)throws Exception {
        String key=shelfKey(manga);
        Bitmap bitmap=memory.get(key);
        if(bitmap!=null)return bitmap;
        File custom=customFile(manga);
        bitmap=custom.isFile()?BitmapFactory.decodeFile(custom.getPath()):null;
        if(bitmap==null&&manga.cover!=null){
            try{bitmap=decodeImage(Uri.parse(manga.cover.uri));}
            catch(IOException|SecurityException ignored){}
        }
        if(bitmap!=null)memory.put(key,bitmap);
        return bitmap;
    }

    boolean hasCustomCover(Library.Manga manga)throws Exception {return customFile(manga).isFile();}

    void setCustomCover(Library.Manga manga,Uri image)throws Exception {
        Bitmap bitmap=decodeImage(image);
        if(bitmap==null)throw new IOException("Image could not be opened");
        try{setCustomCover(manga,bitmap);}finally{bitmap.recycle();}
    }

    private void setCustomCover(Library.Manga manga,Bitmap bitmap)throws Exception {
        if(!customDirectory.isDirectory()&&!customDirectory.mkdirs())throw new IOException("Cannot save cover");
        AtomicFile file=new AtomicFile(customFile(manga));
        FileOutputStream out=file.startWrite();
        try{
            if(!bitmap.compress(Bitmap.CompressFormat.JPEG,88,out))throw new IOException("Cannot encode cover");
            file.finishWrite(out);
        }catch(Exception e){file.failWrite(out);throw e;}
        clearMemory();
    }

    void resetCustomCover(Library.Manga manga)throws Exception {
        File file=customFile(manga);
        new AtomicFile(file).delete();
        if(file.exists())throw new IOException("Cannot reset cover");
        clearMemory();
    }

    private static String shelfKey(Library.Manga manga){
        return manga.cover==null?manga.uri:manga.uri+"|"+manga.cover.key();
    }

    private File customFile(Library.Manga manga)throws Exception {
        return new File(customDirectory,filename(manga.uri));
    }

    private Bitmap decodeImage(Uri uri)throws IOException {
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        try(InputStream in=context.getContentResolver().openInputStream(uri)){
            if(in==null)return null;
            BitmapFactory.decodeStream(in,null,bounds);
        }
        if(bounds.outWidth<=0||bounds.outHeight<=0)return null;
        try(InputStream in=context.getContentResolver().openInputStream(uri)){
            return in==null?null:BitmapFactory.decodeStream(in,null,thumbnailOptions(bounds));
        }
    }

    private static BitmapFactory.Options thumbnailOptions(BitmapFactory.Options bounds){
        BitmapFactory.Options options=new BitmapFactory.Options();
        int sample=1;
        while(Math.max(bounds.outWidth,bounds.outHeight)/(long)sample>720&&sample<65536)sample*=2;
        options.inSampleSize=sample;
        options.inPreferredConfig=Bitmap.Config.RGB_565;
        return options;
    }

    private static String filename(String key)throws Exception {
        return Library.hex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)))+".jpg";
    }
    private void clearMemory(){memory.evictAll();}
}
