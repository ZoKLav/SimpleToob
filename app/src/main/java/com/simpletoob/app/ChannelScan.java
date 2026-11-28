package com.simpletoob.app;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** A bounded number of requests in flight; the list itself has no 64-channel ceiling. */
final class ChannelScan {
    interface Read<T,R>{R read(T item)throws Exception;}
    interface Receive<T,R>{void accept(T item,R result)throws Exception;}
    interface Guard{void check()throws Exception;}
    static <T,R> void run(List<T> items,IntSupplier parallel,ExecutorService executor,Read<T,R> reader,Receive<T,R> receiver,Guard guard,Set<Future<?>> tracked)throws Exception{
        for(int at=0;at<items.size();){
            guard.check();if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            List<T> batch=new ArrayList<>();List<Future<R>> work=new ArrayList<>();
            try{
                int width=Math.max(1,Math.min(2,parallel.getAsInt()));
                while(at<items.size()&&work.size()<width){T item=items.get(at++);Future<R> task=executor.submit(()->reader.read(item));batch.add(item);work.add(task);tracked.add(task);}
                for(int i=0;i<work.size();i++){
                    R value;try{value=work.get(i).get();}catch(ExecutionException e){Throwable cause=e.getCause();if(cause instanceof Exception)throw (Exception)cause;throw e;}
                    guard.check();receiver.accept(batch.get(i),value);
                }
            }finally{for(Future<R> task:work){if(!task.isDone())task.cancel(true);tracked.remove(task);}}
        }
    }
}
