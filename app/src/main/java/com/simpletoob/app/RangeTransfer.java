package com.simpletoob.app;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.*;
import java.util.regex.*;

// -----------------------------------------------------------------------------
// RangeTransfer
// -----------------------------------------------------------------------------
/** Two bounded transfer workers shared across tracks; strict ranges and safe whole-file fallback. */
final class RangeTransfer implements AutoCloseable {
    interface Progress{void update(long complete,long total,long transferred);}
    static final class FileSource {final String url,identity;final File file;ResumeJournal journal;long size=-1,next;String etag="";boolean ranges,claimed;FileSource(String url,File file){this(url,file,url); } FileSource(String url,File file,String identity){this.url=url;this.file=file;this.identity=identity;}}
    private static final int CHUNK=1024*1024;
    private final Predicate<String> allowed;private final Function<String,String> userAgent;private final BooleanSupplier cancelled;private final Progress progress;private final Runnable workerSetup;
    private final Set<HttpURLConnection> active=ConcurrentHashMap.newKeySet();
    private final AtomicLong completed=new AtomicLong(),transferred=new AtomicLong();
    private volatile boolean stopped;private volatile IOException failure;private long total;private int turn;
    RangeTransfer(Predicate<String> allowed,Function<String,String> userAgent,BooleanSupplier cancelled,Progress progress){this(allowed,userAgent,cancelled,progress,()->{});}
    RangeTransfer(Predicate<String> allowed,Function<String,String> userAgent,BooleanSupplier cancelled,Progress progress,Runnable workerSetup){this.workerSetup=workerSetup;this.allowed=allowed;this.userAgent=userAgent;this.cancelled=cancelled;this.progress=progress;}
    private void check()throws InterruptedIOException{if(stopped||cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");}
    private HttpURLConnection open(String source,String range,String etag)throws IOException{
        String url=source;for(int redirect=0;redirect<6;redirect++){check();if(!allowed.test(url))throw new IOException("Unsupported media redirect");HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();active.add(c);c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent",userAgent.apply(url));c.setRequestProperty("Referer","https://www.youtube.com/");c.setRequestProperty("Origin","https://www.youtube.com");c.setRequestProperty("Accept-Encoding","identity");if(range!=null)c.setRequestProperty("Range",range);if(!etag.isEmpty())c.setRequestProperty("If-Match",etag);
            int code;try{code=c.getResponseCode();check();}catch(IOException e){release(c);throw e;}
            if(code==301||code==302||code==303||code==307||code==308){String location=c.getHeaderField("Location");release(c);if(location==null)throw new IOException("Invalid media redirect");url=new URL(new URL(url),location).toString();continue;}return c;
        }throw new IOException("Too many media redirects");
    }
    private void release(HttpURLConnection c){c.disconnect();active.remove(c);}
    private void probe(FileSource file)throws IOException{
        HttpURLConnection c=open(file.url,"bytes=0-0","");try{int code=c.getResponseCode();if(code==206){long[] range=ByteRanges.parse(c.getHeaderField("Content-Range"));if(range==null||range[0]!=0||range[1]!=0)throw new IOException("Invalid media range probe");file.ranges=true;file.size=range[2];try(InputStream in=c.getInputStream()){if(in.read()<0||in.read()!=-1)throw new IOException("Invalid media range body");}}
            else if(code==200){file.size=c.getContentLengthLong();file.ranges=false;}
            else throw new IOException("Media server returned "+code+"; retry the video to refresh its link");
            String etag=c.getHeaderField("ETag");if(etag!=null&&!etag.startsWith("W/"))file.etag=etag;
        }finally{release(c);}
    }
    void download(List<FileSource> files,int concurrency)throws IOException{
        if(files.isEmpty())throw new IOException("No media tracks");total=0;boolean known=true;for(FileSource file:files){probe(file);if(file.ranges){if(file.size>1048576L*8*1024*1024)throw new IOException("Media exceeds resume limit");file.journal=new ResumeJournal(file.file,file.identity,ResumeJournal.validator(file.url,file.etag,file.size),file.size);completed.addAndGet(file.journal.bytes());}if(file.size<=0)known=false;else{if(Long.MAX_VALUE-total<file.size)throw new IOException("Media size overflow");total+=file.size;}}
        // Conservative peak also reserves a destination copy on the same storage volume.
        long copies=files.size()>1?3:2;if(total>0&&(total>(Long.MAX_VALUE-32L*1024*1024)/copies||copies*total+32L*1024*1024>files.get(0).file.getParentFile().getUsableSpace()))throw new IOException("Not enough temporary storage");if(!known)total=-1;report();
        ExecutorService workers=Executors.newFixedThreadPool(Math.max(1,Math.min(3,concurrency)),work->new Thread(()->{workerSetup.run();work.run();},"simpletoob-download-part"));List<Future<?>> jobs=new ArrayList<>();
        try{for(int n=0;n<Math.max(1,Math.min(3,concurrency));n++)jobs.add(workers.submit(()->{try{while(true){check();Task task=next(files);if(task==null)return;if(task.file.ranges)range(task);else whole(task.file);}}catch(IOException e){synchronized(this){if(failure==null)failure=e;}closeConnections();}}));for(Future<?> job:jobs)try{job.get();}catch(InterruptedException e){Thread.currentThread().interrupt();throw new InterruptedIOException("Cancelled");}catch(ExecutionException e){throw new IOException("Transfer worker failed",e.getCause());}if(failure!=null)throw failure;check();for(FileSource file:files)if(file.size>=0&&file.file.length()!=file.size)throw new IOException("Media download ended early");}
        finally{stopped=true;closeConnections();workers.shutdownNow();boolean interrupted=Thread.interrupted(),terminated=false;long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(25);try{while(!terminated&&System.nanoTime()<deadline){try{terminated=workers.awaitTermination(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);}catch(InterruptedException e){interrupted=true;}}if(!terminated)throw new IOException("Transfer cancellation timed out");}finally{if(interrupted)Thread.currentThread().interrupt();}}
    }
    private static final class Task{final FileSource file;final long start,end;Task(FileSource file,long start,long end){this.file=file;this.start=start;this.end=end;}}
    private synchronized Task next(List<FileSource> files){for(int i=0;i<files.size();i++){FileSource f=files.get(turn++%files.size());while(f.ranges&&f.next<f.size&&f.journal.has(f.next))f.next=Math.min(f.size,f.next+CHUNK);if(f.ranges&&f.next<f.size){long start=f.next,end=Math.min(f.size-1,start+CHUNK-1);f.next=end+1;return new Task(f,start,end);}if(!f.ranges&&!f.claimed){f.claimed=true;return new Task(f,0,-1);}}return null;}
    private void range(Task task)throws IOException{
        IOException last=null;for(int attempt=0;attempt<3;attempt++){check();HttpURLConnection c=null;try{c=open(task.file.url,"bytes="+task.start+"-"+task.end,task.file.etag);int code=c.getResponseCode();long[] r=ByteRanges.parse(c.getHeaderField("Content-Range"));if(code!=206||r==null||r[0]!=task.start||r[1]!=task.end||r[2]!=task.file.size)throw new IOException("Media server changed or ignored a verified byte range");String tag=c.getHeaderField("ETag");if(!task.file.etag.isEmpty()&&tag!=null&&!task.file.etag.equals(tag))throw new IOException("Media changed during transfer");long read=0,want=task.end-task.start+1;try(InputStream in=c.getInputStream();RandomAccessFile out=new RandomAccessFile(task.file.file,"rw")){out.seek(task.start);byte[] buffer=new byte[64*1024];int n;while((n=in.read(buffer,0,(int)Math.min(buffer.length,want-read+1)))!=-1){check();if(read+n>want)throw new IOException("Oversized media range");out.write(buffer,0,n);read+=n;transferred.addAndGet(n);report();}if(read!=want)throw new EOFException("Media range ended early");out.getFD().sync();}task.file.journal.commit(task.start);completed.addAndGet(want);report();return;}
            catch(IOException e){last=e;if(c!=null){int code;try{code=c.getResponseCode();}catch(IOException ignored){code=0;}if(code==401||code==403||code==404||code==412||code==416)throw e;}if(attempt<2)try{Thread.sleep(200L*(attempt+1));}catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new InterruptedIOException("Cancelled");}}
            finally{if(c!=null)release(c);}}
        throw last;
    }
    private void whole(FileSource file)throws IOException{
        java.nio.file.Files.deleteIfExists(new File(file.file+".resume").toPath());
        HttpURLConnection c=open(file.url,null,file.etag);try{if(c.getResponseCode()!=200)throw new IOException("Media server returned "+c.getResponseCode());long expected=c.getContentLengthLong();if(file.size>0&&expected>0&&file.size!=expected)throw new IOException("Media changed during transfer");long read=0;try(InputStream in=c.getInputStream();OutputStream out=new BufferedOutputStream(new FileOutputStream(file.file))){byte[] buffer=new byte[128*1024];int n;while((n=in.read(buffer))!=-1){check();if(n+32L*1024*1024>file.file.getParentFile().getUsableSpace())throw new IOException("Not enough temporary storage");out.write(buffer,0,n);read+=n;transferred.addAndGet(n);completed.addAndGet(n);report();}}if(expected>=0&&read!=expected||file.size>=0&&read!=file.size)throw new EOFException("Media download ended early");}finally{release(c);}
    }
    private void report(){progress.update(completed.get(),total,transferred.get());}
    private void closeConnections(){stopped=true;for(HttpURLConnection c:active)c.disconnect();}
    @Override public void close(){closeConnections();}
}

// -----------------------------------------------------------------------------
// ByteRanges
// -----------------------------------------------------------------------------
/** Strict HTTP Content-Range parser shared by streaming and file transfers. */
final class ByteRanges {
    private static final Pattern RANGE=Pattern.compile("bytes ([0-9]+)-([0-9]+)/([0-9]+)");
    static long[] parse(String value){if(value==null)return null;Matcher m=RANGE.matcher(value);if(!m.matches())return null;try{long a=Long.parseLong(m.group(1)),b=Long.parseLong(m.group(2)),n=Long.parseLong(m.group(3));return a<=b&&b<n?new long[]{a,b,n}:null;}catch(NumberFormatException e){return null;}}
}

// -----------------------------------------------------------------------------
// ResumeJournal
// -----------------------------------------------------------------------------
/** Completed chunks only: media is synced before an atomic checkpoint is published. */
final class ResumeJournal {
    private final File journal;
    private final Properties metadata=new Properties();
    private final BitSet chunks=new BitSet();
    private final long size;
    ResumeJournal(File media,String identity,String validator,long size)throws IOException{
        this.size=size;journal=new File(media+".resume");
        if(journal.isFile()&&journal.length()<1024*1024)try(InputStream in=new FileInputStream(journal)){
            Properties saved=new Properties();saved.load(in);
            if(media.isFile()&&identity.equals(saved.getProperty("identity"))&&!validator.isEmpty()&&validator.equals(saved.getProperty("validator"))&&Long.toString(size).equals(saved.getProperty("size"))){
                BitSet restored=BitSet.valueOf(Base64.getDecoder().decode(saved.getProperty("chunks","")));
                if(restored.length()<=(size+1048575)/1048576)for(int i=restored.nextSetBit(0);i>=0;i=restored.nextSetBit(i+1))if(Math.min(size,(i+1L)*1048576)<=media.length())chunks.set(i);
            }
        }catch(IllegalArgumentException ignored){}catch(IOException ignored){}
        metadata.setProperty("identity",identity);metadata.setProperty("validator",validator);metadata.setProperty("size",Long.toString(size));
        if(chunks.isEmpty())try(RandomAccessFile out=new RandomAccessFile(media,"rw")){out.setLength(0);}
        // Never trust a stale journal if resetting the media was interrupted.
        save();
    }
    static String validator(String url,String etag,long size){
        if(!etag.isEmpty()&&!etag.startsWith("W/"))return "etag:"+etag;
        try{java.net.URI uri=java.net.URI.create(url);String host=uri.getHost();if(!"https".equals(uri.getScheme())||host==null||!(host.equals("googlevideo.com")||host.endsWith(".googlevideo.com")))return "";
            Map<String,String> params=new HashMap<>();String query=uri.getRawQuery();if(query==null)return "";for(String part:query.split("&")){String[] p=part.split("=",2);if(p.length==2&&Arrays.asList("id","itag","lmt","clen").contains(p[0])){if(params.put(p[0],p[1])!=null)return "";}}
            String id=params.get("id"),itag=params.get("itag"),lmt=params.get("lmt"),length=params.get("clen");
            if(id==null||id.length()>256||itag==null||!itag.matches("[0-9]{1,6}")||lmt==null||!lmt.matches("[0-9]{1,20}")||!Long.toString(size).equals(length))return "";
            return "cdn:"+id+":"+itag+":"+lmt+":"+length;
        }catch(Exception e){return "";}
    }
    synchronized boolean has(long start){return chunks.get((int)(start/1048576));}
    synchronized long bytes(){long bytes=0;for(int i=chunks.nextSetBit(0);i>=0;i=chunks.nextSetBit(i+1))bytes+=Math.min(1048576,size-i*1048576L);return bytes;}
    synchronized void commit(long start)throws IOException{chunks.set((int)(start/1048576));save();}
    private void save()throws IOException{
        metadata.setProperty("chunks",Base64.getEncoder().encodeToString(chunks.toByteArray()));File temp=new File(journal+".tmp");
        try(FileOutputStream out=new FileOutputStream(temp)){metadata.store(out,null);out.getFD().sync();}
        try{Files.move(temp.toPath(),journal.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp.toPath(),journal.toPath(),StandardCopyOption.REPLACE_EXISTING);}
    }
}
