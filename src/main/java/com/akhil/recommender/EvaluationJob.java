package com.akhil.recommender;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.conf.Configured;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.DoubleWritable;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.util.Tool;
import org.apache.hadoop.util.ToolRunner;

import java.io.IOException;

/**
 * Distributed Evaluation Job
 *
 * Computes MAE (Mean Absolute Error) and RMSE (Root Mean Squared Error)
 * for model predictions vs actual ratings using MapReduce.
 *
 * Input:
 *   - Test set: userId,itemId,actualRating
 *   - Predictions: userId,itemId,predictedRating
 *
 * Output:
 *   - MAE and RMSE values
 *
 * @author P Akhil
 */
public class EvaluationJob extends Configured implements Tool {

    public static class ErrorMapper extends Mapper<LongWritable, Text, Text, DoubleWritable> {
        private Text outKey = new Text();

        @Override
        protected void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {

            String[] fields = value.toString().split(",");
            if (fields.length < 4) return;

            try {
                double actual = Double.parseDouble(fields[2]);
                double predicted = Double.parseDouble(fields[3]);
                double absError = Math.abs(actual - predicted);
                double sqError = Math.pow(actual - predicted, 2);

                outKey.set("MAE");
                context.write(outKey, new DoubleWritable(absError));

                outKey.set("MSE");
                context.write(outKey, new DoubleWritable(sqError));

                outKey.set("COUNT");
                context.write(outKey, new DoubleWritable(1.0));
            } catch (NumberFormatException e) {
                // Skip malformed records
            }
        }
    }

    public static class MetricsReducer extends Reducer<Text, DoubleWritable, Text, DoubleWritable> {
        private double totalAE = 0;
        private double totalSE = 0;
        private long count = 0;

        @Override
        protected void reduce(Text key, Iterable<DoubleWritable> values, Context context)
                throws IOException, InterruptedException {

            double sum = 0;
            for (DoubleWritable value : values) {
                sum += value.get();
            }

            switch (key.toString()) {
                case "MAE":
                    totalAE = sum;
                    break;
                case "MSE":
                    totalSE = sum;
                    break;
                case "COUNT":
                    count = (long) sum;
                    break;
            }
        }

        @Override
        protected void cleanup(Context context) throws IOException, InterruptedException {
            if (count > 0) {
                double mae = totalAE / count;
                double rmse = Math.sqrt(totalSE / count);

                context.write(new Text("MAE"), new DoubleWritable(mae));
                context.write(new Text("RMSE"), new DoubleWritable(rmse));
                context.write(new Text("COUNT"), new DoubleWritable(count));
            }
        }
    }

    @Override
    public int run(String[] args) throws Exception {
        Job job = Job.getInstance(getConf(), "ALS Evaluation");
        job.setJarByClass(EvaluationJob.class);

        job.setMapperClass(ErrorMapper.class);
        job.setReducerClass(MetricsReducer.class);
        job.setNumReduceTasks(1);  // Single reducer for global metrics

        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(DoubleWritable.class);

        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));

        return job.waitForCompletion(true) ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        int exitCode = ToolRunner.run(new Configuration(), new EvaluationJob(), args);
        System.exit(exitCode);
    }
}
