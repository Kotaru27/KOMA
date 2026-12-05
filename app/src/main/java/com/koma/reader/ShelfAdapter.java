package com.koma.reader;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

final class ShelfAdapter extends RecyclerView.Adapter<ShelfAdapter.Card> {
    static final int RESUME=1;
    private static final int ACCENT=0xffefd5a0;
    private final MainActivity activity;
    private List<Library.Manga> manga=Collections.emptyList();
    private Map<String,Library.Position> positions=Collections.emptyMap();
    private Library.Manga resume;

    ShelfAdapter(MainActivity activity){this.activity=activity;}

    void set(List<Library.Manga> manga,Map<String,Library.Position> positions,Library.Manga resume){
        this.manga=manga;
        this.positions=positions;
        this.resume=resume;
        notifyDataSetChanged();
    }

    @Override public int getItemCount(){return manga.size()+(resume==null?0:1);}

    @Override public int getItemViewType(int position){return resume!=null&&position==0?RESUME:0;}

    @Override public Card onCreateViewHolder(ViewGroup parent,int type){
        boolean isResume=type==RESUME;
        LinearLayout root=new LinearLayout(activity);
        root.setOrientation(isResume?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        root.setGravity(isResume?Gravity.CENTER_VERTICAL:Gravity.TOP);
        RecyclerView.LayoutParams params=new RecyclerView.LayoutParams(-1,-2);
        params.setMargins(dp(4),dp(4),dp(4),dp(isResume?12:8));
        root.setLayoutParams(params);
        root.setBackground(activity.rounded(isResume?0xff211d16:0xff151515,12));
        root.setClipToOutline(true);
        root.setForeground(new RippleDrawable(ColorStateList.valueOf(0x27ffffff),null,null));
        root.setFocusable(true);

        FrameLayout art=isResume?new FrameLayout(activity):new FrameLayout(activity){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                int width=View.MeasureSpec.getSize(widthSpec);
                super.onMeasure(widthSpec,View.MeasureSpec.makeMeasureSpec(Math.round(width*1.4f),View.MeasureSpec.EXACTLY));
            }
        };
        art.setBackgroundColor(0xff26241f);
        TextView placeholder=activity.text("▤",isResume?21:34,0xff8a8070);
        placeholder.setGravity(Gravity.CENTER);
        art.addView(placeholder,new FrameLayout.LayoutParams(-1,-1));
        ImageView image=new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.addView(image,new FrameLayout.LayoutParams(-1,-1));
        root.addView(art,new LinearLayout.LayoutParams(isResume?dp(72):-1,isResume?dp(100):-2));

        LinearLayout labels=new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(12),dp(10),dp(12),dp(10));
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if(isResume){
            TextView label=activity.text("Continue reading",12,ACCENT);
            labels.addView(label);
        }
        TextView title=activity.text("",isResume?17:15,Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        if(!isResume)title.setMinLines(2);
        labels.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView detail=activity.text("",12,0xffc4beb3);
        detail.setMaxLines(isResume?2:1);
        detail.setEllipsize(TextUtils.TruncateAt.END);
        detail.setPadding(0,dp(4),0,0);
        labels.addView(detail,new LinearLayout.LayoutParams(-1,-2));
        ProgressBar progress=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(ACCENT));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0xff504735));
        LinearLayout.LayoutParams bar=new LinearLayout.LayoutParams(-1,dp(4));
        bar.topMargin=dp(8);
        labels.addView(progress,bar);
        root.addView(labels,isResume?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2));
        return new Card(root,image,title,detail,progress);
    }

    @Override public void onBindViewHolder(Card card,int position){
        cancel(card);
        card.image.animate().cancel();
        card.image.setAlpha(1f);
        card.image.setImageDrawable(null);
        card.loaded=false;
        boolean isResume=getItemViewType(position)==RESUME;
        Library.Manga item=isResume?resume:manga.get(position-(resume==null?0:1));
        card.manga=item;
        Library.Position progress=positions.get(item.uri);
        String detail=isResume?MainActivity.chapterTitle(progress.name)+" · Page "+(progress.page+1)+" of "+progress.total
            :item.chapters.size()+(item.chapters.size()==1?" chapter":" chapters");
        card.title.setText(item.name);
        card.detail.setText(detail);
        card.progress.setVisibility(progress==null?View.INVISIBLE:View.VISIBLE);
        if(progress!=null){
            card.progress.setMax(progress.total);
            card.progress.setProgress(progress.page+1);
        }
        String state=!isResume&&progress!=null?", reading "+MainActivity.chapterTitle(progress.name)+", page "+(progress.page+1)+" of "+progress.total:"";
        card.itemView.setContentDescription((isResume?"Continue reading ":"")+item.name+", "+detail+state);
        card.itemView.setOnClickListener(v->{
            if(isResume){activity.hideKeyboard();activity.resume(item,true);}
            else activity.browseChapters(item);
        });
        if(card.itemView.isAttachedToWindow())load(card);
    }

    @Override public void onViewAttachedToWindow(Card card){load(card);}
    @Override public void onViewDetachedFromWindow(Card card){cancel(card);}
    @Override public void onViewRecycled(Card card){
        cancel(card);
        card.manga=null;
        card.image.animate().cancel();
        card.image.setImageDrawable(null);
    }

    void visit(RecyclerView rows,boolean visible){
        if(rows.getAdapter()!=this)return;
        for(int i=0;i<rows.getChildCount();i++){
            RecyclerView.ViewHolder holder=rows.getChildViewHolder(rows.getChildAt(i));
            if(holder instanceof Card){if(visible)load((Card)holder);else cancel((Card)holder);}
        }
    }

    private void load(Card card){
        Library.Manga item=card.manga;
        if(item==null||card.loaded||card.task!=null||!activity.shelfVisible())return;
        Bitmap cached=activity.covers.cached(item);
        if(cached!=null){display(card,cached,false);return;}
        int token=card.token;
        card.task=activity.coverWorker.submit(()->{
            Bitmap result;
            try{result=activity.covers.cover(item);}
            catch(Exception|OutOfMemoryError ignored){result=null;}
            Bitmap image=result;
            activity.main.post(()->{
                if(activity.dead||card.token!=token)return;
                card.task=null;
                if(!activity.shelfVisible())return;
                card.loaded=true;
                if(image!=null)display(card,image,true);
            });
        });
    }

    private void display(Card card,Bitmap image,boolean animate){
        card.loaded=true;
        card.image.setImageBitmap(image);
        if(animate){
            card.image.setAlpha(0f);
            card.image.animate().alpha(1f).setDuration(140).start();
        }
    }

    private void cancel(Card card){
        card.token++;
        if(card.task!=null){card.task.cancel(true);activity.coverWorker.purge();card.task=null;}
    }

    private int dp(float value){return activity.dp(value);}

    static final class Card extends RecyclerView.ViewHolder {
        final ImageView image;
        final TextView title,detail;
        final ProgressBar progress;
        Library.Manga manga;
        Future<?> task;
        int token;
        boolean loaded;

        Card(View root,ImageView image,TextView title,TextView detail,ProgressBar progress){
            super(root);
            this.image=image;this.title=title;this.detail=detail;this.progress=progress;
        }
    }
}
