# Setup Guide

## Prerequisites

- 3 Ubuntu 20.04 LTS machines (1 master + 2 workers)
- Java 11+ on all nodes
- SSH passwordless access from master to workers
- Maven 3.6+
- Python 3.10+

## Cluster Setup

### 1. Install Hadoop on all nodes

```bash
wget https://downloads.apache.org/hadoop/common/hadoop-3.3.6/hadoop-3.3.6.tar.gz
tar -xzvf hadoop-3.3.6.tar.gz
sudo mv hadoop-3.3.6 /usr/local/hadoop
```

### 2. Set environment variables

Add to `~/.bashrc`:

```bash
export HADOOP_HOME=/usr/local/hadoop
export HADOOP_INSTALL=$HADOOP_HOME
export HADOOP_MAPRED_HOME=$HADOOP_HOME
export HADOOP_COMMON_HOME=$HADOOP_HOME
export HADOOP_HDFS_HOME=$HADOOP_HOME
export YARN_HOME=$HADOOP_HOME
export PATH=$PATH:$HADOOP_HOME/sbin:$HADOOP_HOME/bin
```

### 3. Configure Hadoop

Copy configuration files from `config/` to `$HADOOP_HOME/etc/hadoop/`:

```bash
cp config/*.xml $HADOOP_HOME/etc/hadoop/
```

### 4. Update workers file

On master, edit `$HADOOP_HOME/etc/hadoop/workers`:

```
worker1
worker2
```

### 5. Format NameNode (master only)

```bash
hdfs namenode -format
```

### 6. Start cluster

```bash
./scripts/start_cluster.sh
```

## Verify Setup

```bash
# Check HDFS
hdfs dfsadmin -report

# Check YARN
yarn node -list

# Open Web UIs
# - NameNode: http://master:9870
# - ResourceManager: http://master:8088
```

## Install Apache Mahout

```bash
wget https://archive.apache.org/dist/mahout/0.13.0/apache-mahout-distribution-0.13.0.tar.gz
tar -xzvf apache-mahout-distribution-0.13.0.tar.gz
sudo mv apache-mahout-distribution-0.13.0 /usr/local/mahout
export MAHOUT_HOME=/usr/local/mahout
export PATH=$PATH:$MAHOUT_HOME/bin
```
