package com.akhil.recommender;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.conf.Configured;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.io.NullWritable;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.util.Tool;
import org.apache.hadoop.util.ToolRunner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * Rating Data Preprocessor
 *
 * MapReduce job to clean and normalize raw rating data:
 * 1. Filters out malformed records
 * 2. Removes ratings outside valid range [1-5]
 * 3. Deduplicates user-item pairs
 * 4. Normalizes timestamps
 *
 * Input format:  userId,itemId,rating,timestamp
 * Output format: userId,itemId,rating
 *
 * @author P Akhil
 */
public class RatingPreprocessor extends Configured implements Tool {

    private static final Logger LOG = LoggerFactory.getLogger(RatingPreprocessor.class);

    public static class CleanMapper extends Mapper<LongWritable, Text, Text, Text> {
        private static final double MIN_RATING = 1.0;
        private static final double MAX_RATING = 5.0;
        private Text outKey = new Text();
        private Text outValue = new Text();

        @Override
        protected void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {

            // Skip header
            if (key.get() == 0 && value.toString().contains("userId")) {
                return;
            }

            String[] fields = value.toString().split(",");

            if (fields.length < 3) {
                context.getCounter("DataQuality", "MALFORMED").increment(1);
                return;
            }

            try {
                String userId = fields[0].trim();
                String itemId = fields[1].trim();
                double rating = Double.parseDouble(fields[2].trim());

                // Validate rating range
                if (rating < MIN_RATING || rating > MAX_RATING) {
                    context.getCounter("DataQuality", "OUT_OF_RANGE").increment(1);
                    return;
                }

                // Validate IDs
                if (userId.isEmpty() || itemId.isEmpty()) {
                    context.getCounter("DataQuality", "EMPTY_ID").increment(1);
                    return;
                }

                outKey.set(userId + "\t" + itemId);
                outValue.set(String.valueOf(rating));
                context.write(outKey, outValue);

                context.getCounter("DataQuality", "VALID_RECORDS").increment(1);

            } catch (NumberFormatException e) {
                context.getCounter("DataQuality", "PARSE_ERROR").increment(1);
            }
        }
    }

    public static class DedupReducer extends Reducer<Text, Text, NullWritable, Text> {
        private Text outValue = new Text();

        @Override
        protected void reduce(Text key, Iterable<Text> values, Context context)
                throws IOException, InterruptedException {

            // Take average rating if multiple ratings for same user-item pair
            double sum = 0;
            int count = 0;

            for (Text value : values) {
                sum += Double.parseDouble(value.toString());
                count++;
            }

            double avgRating = sum / count;

            String[] keyParts = key.toString().split("\t");
            String output = String.format("%s,%s,%.2f", keyParts[0], keyParts[1], avgRating);
            outValue.set(output);
            context.write(NullWritable.get(), outValue);

            if (count > 1) {
                context.getCounter("DataQuality", "DEDUPLICATED").increment(count - 1);
            }
        }
    }

    @Override
    public int run(String[] args) throws Exception {
        if (args.length != 2) {
            LOG.error("Usage: RatingPreprocessor <input> <output>");
            return -1;
        }

        Job job = Job.getInstance(getConf(), "Rating Data Preprocessor");
        job.setJarByClass(RatingPreprocessor.class);

        job.setMapperClass(CleanMapper.class);
        job.setReducerClass(DedupReducer.class);

        job.setMapOutputKeyClass(Text.class);
        job.setMapOutputValueClass(Text.class);

        job.setOutputKeyClass(NullWritable.class);
        job.setOutputValueClass(Text.class);

        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));

        return job.waitForCompletion(true) ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        int exitCode = ToolRunner.run(new Configuration(), new RatingPreprocessor(), args);
        System.exit(exitCode);
    }
}
