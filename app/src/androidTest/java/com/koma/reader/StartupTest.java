package com.koma.reader;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import android.graphics.Bitmap;
@RunWith(AndroidJUnit4.class)
public class StartupTest {
 @Test public void activityStarts(){try(ActivityScenario<MainActivity> s=ActivityScenario.launch(MainActivity.class)){s.onActivity(a->{assertNotNull(a.findViewById(android.R.id.content));assertEquals(1,a.pager.getCurrentItem());assertNotNull(a.search);assertSame(a.shelfLayout,a.libraryRows.getLayoutManager());assertNotNull(a.stateButton);assertNotNull(a.chapterHeading);});}}
 @Test public void archiveIndexAndDecode() throws Exception {
   android.content.Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
   File f=new File(c.getCacheDir(),"fixture.cbz");Bitmap b=Bitmap.createBitmap(32,48,Bitmap.Config.ARGB_8888);
   try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){for(String name:List.of("10.png","2.png","1.png")){z.putNextEntry(new ZipEntry(name));b.compress(Bitmap.CompressFormat.PNG,100,z);z.closeEntry();}z.putNextEntry(new ZipEntry("3.png"));z.write(new byte[]{1,2,3});z.closeEntry();}
   b.recycle();
   Archives a=new Archives(c);Library.Chapter ch=new Library.Chapter("fixture",android.net.Uri.fromFile(f).toString(),f.length(),f.lastModified());
   List<Archives.Page> pages=a.index(ch);assertEquals(4,pages.size());assertEquals("1.png",pages.get(0).entry);assertEquals("10.png",pages.get(3).entry);assertEquals(32,a.decode(pages.get(0),100).getWidth());
   try{a.decode(pages.get(2),100);fail("Corrupt page decoded");}catch(IOException expected){}
   f.delete();
 }

 @Test public void shelfUsesCustomThenFolderAndNeverChapterArt() throws Exception {
   android.content.Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
   File folder=java.nio.file.Files.createTempDirectory(context.getCacheDir().toPath(),"shelf").toFile();
   File sidecar=new File(folder,"cover.jpg");
   File archive=new File(folder,"Chapter 01 (ab1234).cbz");
   File pickedImage=new File(folder,"picked.jpg");
   Bitmap page=Bitmap.createBitmap(32,48,Bitmap.Config.ARGB_8888);
   Bitmap explicit=Bitmap.createBitmap(16,24,Bitmap.Config.ARGB_8888);
   Bitmap chosen=Bitmap.createBitmap(24,36,Bitmap.Config.ARGB_8888);
   Library.Manga manga=new Library.Manga("Shelf fixture",android.net.Uri.fromFile(folder).toString());
   CoverStore covers=new CoverStore(context);
   try {
     try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(archive))){
       zip.putNextEntry(new ZipEntry("1.png"));
       page.compress(Bitmap.CompressFormat.PNG,100,zip);zip.closeEntry();
     }
     try(OutputStream out=new FileOutputStream(sidecar)){explicit.compress(Bitmap.CompressFormat.JPEG,90,out);}
     try(OutputStream out=new FileOutputStream(pickedImage)){chosen.compress(Bitmap.CompressFormat.JPEG,90,out);}
     manga.chapters.add(chapter(archive));
     assertNull(covers.cover(manga));
     assertNull(covers.cached(manga));
     manga.cover=chapter(sidecar);
     assertEquals(16,covers.cover(manga).getWidth());
     covers.setCustomCover(manga,android.net.Uri.fromFile(pickedImage));
     assertEquals(24,covers.cover(manga).getWidth());
     assertEquals(24,new CoverStore(context).cover(manga).getWidth());
     covers.resetCustomCover(manga);
     assertEquals(16,covers.cover(manga).getWidth());
     manga.cover=null;
     assertNull(covers.cover(manga));
     try(OutputStream out=new FileOutputStream(sidecar)){out.write(1);}
     manga.cover=chapter(sidecar);
     assertNull(covers.cover(manga));
   }finally {
     covers.resetCustomCover(manga);
     page.recycle();explicit.recycle();chosen.recycle();
     sidecar.delete();archive.delete();pickedImage.delete();folder.delete();
   }
 }

 @Test public void shelfResumeOpensSavedSeriesAndCoverOpensChapters(){
   try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
     scenario.onActivity(activity->{
       Library.Manga manga=new Library.Manga("Shelf resume fixture","file:///missing-test-series");
       Library.Chapter chapter=new Library.Chapter("Chapter 02 (ab1234).cbz","file:///missing-test-series/chapter.cbz",1,1);
       manga.chapters.add(chapter);
       activity.mangas=List.of(manga);
       activity.library.save(manga,chapter,4,-10,12);
       try{
         activity.pager.setCurrentItem(2,false);activity.renderLibrary();
         assertEquals(2,activity.shelfAdapter.getItemCount());
         assertEquals(ShelfAdapter.RESUME,activity.shelfAdapter.getItemViewType(0));
         assertEquals(activity.shelfLayout.getSpanCount(),activity.shelfLayout.getSpanSizeLookup().getSpanSize(0));
         ShelfAdapter.Card cover=activity.shelfAdapter.createViewHolder(activity.libraryRows,0);
         activity.shelfAdapter.bindViewHolder(cover,1);
         cover.itemView.performClick();
         assertSame(manga,activity.browsing);
         assertSame(activity.libraryLayout,activity.libraryRows.getLayoutManager());
         activity.leaveChapters();
         ShelfAdapter.Card resume=activity.shelfAdapter.createViewHolder(activity.libraryRows,ShelfAdapter.RESUME);
         activity.shelfAdapter.bindViewHolder(resume,0);
         assertEquals("Chapter 02 · Page 5 of 12",resume.detail.getText().toString());
         resume.itemView.performClick();
         assertSame(manga,activity.selected);
         assertEquals(1,activity.pager.getCurrentItem());
       }finally{
         activity.library.prefs.edit().remove("pos:"+manga.uri).remove("active").apply();
       }
     });
   }
 }

 private static Library.Chapter chapter(File file){
   return new Library.Chapter(file.getName(),android.net.Uri.fromFile(file).toString(),file.length(),file.lastModified());
 }
}
