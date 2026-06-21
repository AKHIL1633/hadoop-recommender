#!/bin/bash
# Start Hadoop cluster (3-node setup)
# Author: P Akhil

set -e

HADOOP_HOME="${HADOOP_HOME:-/usr/local/hadoop}"
NODES=("master" "worker1" "worker2")

echo "=========================================="
echo "Starting Hadoop Cluster"
echo "=========================================="

# Check Hadoop installation
if [ ! -d "$HADOOP_HOME" ]; then
    echo "ERROR: HADOOP_HOME not found at $HADOOP_HOME"
    exit 1
fi

# Format NameNode (only on first run)
if [ ! -d "/data/hadoop/dfs/name" ]; then
    echo "First-time setup: formatting NameNode..."
    $HADOOP_HOME/bin/hdfs namenode -format -force
fi

# Start HDFS
echo "Starting HDFS..."
$HADOOP_HOME/sbin/start-dfs.sh

# Start YARN
echo "Starting YARN..."
$HADOOP_HOME/sbin/start-yarn.sh

# Start MapReduce History Server
$HADOOP_HOME/sbin/mr-jobhistory-daemon.sh start historyserver

# Wait for services
sleep 5

echo ""
echo "Cluster Status:"
$HADOOP_HOME/bin/hdfs dfsadmin -report | head -20

echo ""
echo "=========================================="
echo "Cluster started successfully!"
echo ""
echo "Web UIs:"
echo "  - HDFS NameNode:  http://master:9870"
echo "  - YARN ResourceManager: http://master:8088"
echo "  - JobHistory: http://master:19888"
echo "=========================================="
