package com.akhil.recommender;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.conf.Configured;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.util.Tool;
import org.apache.hadoop.util.ToolRunner;
import org.apache.mahout.cf.taste.hadoop.als.ParallelALSFactorizationJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ALS Matrix Factorization Driver
 *
 * Distributed Alternating Least Squares for collaborative filtering
 * recommendations on a Hadoop cluster.
 *
 * Usage:
 *   hadoop jar recommender.jar com.akhil.recommender.ALSDriver \
 *     /input/ratings.csv \
 *     /output/als-model \
 *     0.1 20 15
 *
 * @author P Akhil
 */
public class ALSDriver extends Configured implements Tool {

    private static final Logger LOG = LoggerFactory.getLogger(ALSDriver.class);

    @Override
    public int run(String[] args) throws Exception {
        if (args.length < 2) {
            LOG.error("Usage: ALSDriver <input> <output> [lambda] [features] [iterations]");
            return -1;
        }

        String inputPath = args[0];
        String outputPath = args[1];
        String lambda = args.length > 2 ? args[2] : "0.1";
        String numFeatures = args.length > 3 ? args[3] : "20";
        String numIterations = args.length > 4 ? args[4] : "15";

        LOG.info("Starting ALS Job with:");
        LOG.info("  Input: {}", inputPath);
        LOG.info("  Output: {}", outputPath);
        LOG.info("  Lambda: {}", lambda);
        LOG.info("  Features: {}", numFeatures);
        LOG.info("  Iterations: {}", numIterations);

        ParallelALSFactorizationJob alsJob = new ParallelALSFactorizationJob();
        alsJob.setConf(getConf());

        String[] alsArgs = {
            "--input", inputPath,
            "--output", outputPath,
            "--lambda", lambda,
            "--implicitFeedback", "false",
            "--numFeatures", numFeatures,
            "--numIterations", numIterations,
            "--numThreadsPerSolver", "4"
        };

        long startTime = System.currentTimeMillis();
        int result = ToolRunner.run(alsJob, alsArgs);
        long duration = (System.currentTimeMillis() - startTime) / 1000;

        LOG.info("ALS Job completed in {} seconds with status: {}", duration, result);

        return result;
    }

    public static void main(String[] args) throws Exception {
        Configuration conf = new Configuration();
        int exitCode = ToolRunner.run(conf, new ALSDriver(), args);
        System.exit(exitCode);
    }
}
