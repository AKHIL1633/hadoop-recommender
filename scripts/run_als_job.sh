#!/bin/bash
# Run ALS Matrix Factorization Job
# Author: P Akhil

set -e

HADOOP_HOME="${HADOOP_HOME:-/usr/local/hadoop}"
JAR_FILE="${JAR_FILE:-./target/recommender-1.0-SNAPSHOT.jar}"
INPUT_PATH="${INPUT_PATH:-/data/ratings/train_ratings.csv}"
OUTPUT_PATH="${OUTPUT_PATH:-/data/output/als-model}"
LAMBDA="${LAMBDA:-0.1}"
NUM_FEATURES="${NUM_FEATURES:-20}"
NUM_ITERATIONS="${NUM_ITERATIONS:-15}"

echo "=========================================="
echo "Running ALS Matrix Factorization Job"
echo "=========================================="
echo "Input:        $INPUT_PATH"
echo "Output:       $OUTPUT_PATH"
echo "Lambda:       $LAMBDA"
echo "Features:     $NUM_FEATURES"
echo "Iterations:   $NUM_ITERATIONS"
echo "=========================================="

# Verify input exists
$HADOOP_HOME/bin/hdfs dfs -test -e $INPUT_PATH
if [ $? -ne 0 ]; then
    echo "ERROR: Input path does not exist on HDFS: $INPUT_PATH"
    exit 1
fi

# Remove old output if exists
$HADOOP_HOME/bin/hdfs dfs -rm -r -f $OUTPUT_PATH

# Run ALS job
START_TIME=$(date +%s)

$HADOOP_HOME/bin/hadoop jar $JAR_FILE com.akhil.recommender.ALSDriver \
    $INPUT_PATH \
    $OUTPUT_PATH \
    $LAMBDA \
    $NUM_FEATURES \
    $NUM_ITERATIONS

END_TIME=$(date +%s)
DURATION=$((END_TIME - START_TIME))

echo ""
echo "=========================================="
echo "ALS Job completed in $DURATION seconds"
echo "Output: $OUTPUT_PATH"
echo ""
echo "Listing output files:"
$HADOOP_HOME/bin/hdfs dfs -ls $OUTPUT_PATH
echo "=========================================="
