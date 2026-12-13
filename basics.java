import java.lang.*;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

class RaceConditionThread extends Thread {
    @Override
    public void run() {
        for (int i = 0; i < 1000; i++) {
                basics.count++;
        }
    }
}

class SemaphoreThread extends Thread {
    @Override
    public void run() {
    
        try {
            basics.flip.acquire();
            for (int i = 0; i < 1000; i++) {
                basics.count++;
            }     
        } catch (Exception e) {
            System.err.println(e);
        } finally{
            basics.flip.release();
        }
        
    }
}


class SynchronizedThread extends Thread {
    
    @Override
    public void run() {
        for (int i = 0; i < 1000; i++) {
            synchronized (basics.finalLock){
                basics.count++;
            }
        }
    }
}

class AtomicIntegerThread extends Thread{
    @Override
    public void run(){
        int updatedValue = basics.counter.addAndGet(1000);
    }
}

public class basics{
    static int count = 0;
    final static Semaphore flip = new Semaphore(1);
    final static Object finalLock = new Object(); //The lock should reside alongside the shared state it protects (basics).
    static final AtomicInteger counter = new AtomicInteger();

    static void countModifierNaive(){

        try {
            Thread[] threads = new Thread[10];
            
            for (int i = 0; i < threads.length; i++) {
                threads[i] = new RaceConditionThread();
                threads[i].start();
            }
            
            for (int i = 0; i < threads.length; i++) {
                threads[i].join();
            }

            System.out.println(count);            
        } catch (Exception e) {
            System.err.println(e);
        }


    }

    static void countModifierSemaphore(){
        
        try {

            Thread[] threads = new Thread[10];
    
            for (int i = 0; i < threads.length; i++) {
                threads[i] = new SemaphoreThread();
                threads[i].start();
            }
    
            for (int i = 0; i < threads.length; i++) {
                threads[i].join();
            }
    
            System.out.println(count);
    
        } catch (Exception e) {
            System.err.println("Done!");
        }

    }

    static void countModifierSynchronized(){
        try {

            Thread[] threads = new Thread[10];
    
            for (int i = 0; i < threads.length; i++) {
                threads[i] = new SynchronizedThread();
                threads[i].start();
            }
    
            for (int i = 0; i < threads.length; i++) {
                threads[i].join();
            }
    
            System.out.println(count);
    
        } catch (Exception e) {
            System.err.println("Done!");
        }
    }
    static void countModifierAtomicInteger(){
        try {

            Thread[] threads = new Thread[10];
    
            for (int i = 0; i < threads.length; i++) {
                threads[i] = new AtomicIntegerThread();
                threads[i].start();
            }
    
            for (int i = 0; i < threads.length; i++) {
                threads[i].join();
            }
    
            System.out.println(counter.get());
    
        } catch (Exception e) {
            System.err.println("Done!");
        }
    }


    
    public static void main(String[] args) {
        countModifierAtomicInteger();
    }
}
// we will use locking