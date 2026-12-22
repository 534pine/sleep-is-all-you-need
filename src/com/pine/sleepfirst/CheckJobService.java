package com.pine.sleepfirst;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Periodic background check, roughly every 6 hours when network is available. */
public class CheckJobService extends JobService {
    private Thread worker;

    @Override
    public boolean onStartJob(final JobParameters params) {
        worker = new Thread(new Runnable() {
            @Override public void run() {
                try { ModelChecker.check(getApplicationContext()); }
                catch (Exception ignored) { }
                jobFinished(params, false);
            }
        }, "sleepfirst-check");
        worker.start();
        return true; // work continues on the worker thread
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        if (worker != null) worker.interrupt();
        return true; // reschedule: a missed check is fine, sleep comes first
    }
}
