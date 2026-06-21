"""
Data Preprocessing for Distributed Recommender System

Performs initial data cleaning and exploration before uploading to HDFS:
- Loads raw rating data
- Filters invalid records
- Computes basic statistics
- Splits into train/test sets
- Outputs clean CSV ready for Hadoop ingestion

Author: P Akhil
"""

import pandas as pd
import numpy as np
from sklearn.model_selection import train_test_split
from pathlib import Path
import argparse
import logging

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] %(message)s'
)
logger = logging.getLogger(__name__)


def load_ratings(input_path: str) -> pd.DataFrame:
    """Load raw ratings CSV with validation."""
    logger.info(f"Loading ratings from {input_path}")
    df = pd.read_csv(input_path)

    expected_cols = {'userId', 'itemId', 'rating'}
    if not expected_cols.issubset(df.columns):
        raise ValueError(f"Missing required columns. Expected: {expected_cols}, Got: {df.columns.tolist()}")

    logger.info(f"Loaded {len(df):,} records")
    return df


def clean_ratings(df: pd.DataFrame) -> pd.DataFrame:
    """Clean and validate rating data."""
    initial_count = len(df)

    # Drop nulls
    df = df.dropna(subset=['userId', 'itemId', 'rating'])

    # Filter rating range [1, 5]
    df = df[(df['rating'] >= 1.0) & (df['rating'] <= 5.0)]

    # Convert types
    df['userId'] = df['userId'].astype(int)
    df['itemId'] = df['itemId'].astype(int)
    df['rating'] = df['rating'].astype(float)

    # Deduplicate (keep first occurrence)
    df = df.drop_duplicates(subset=['userId', 'itemId'])

    final_count = len(df)
    removed = initial_count - final_count
    logger.info(f"Cleaning: removed {removed:,} records ({removed/initial_count*100:.2f}%)")

    return df


def compute_statistics(df: pd.DataFrame) -> dict:
    """Compute dataset statistics."""
    stats = {
        'num_records': len(df),
        'num_users': df['userId'].nunique(),
        'num_items': df['itemId'].nunique(),
        'avg_rating': df['rating'].mean(),
        'rating_std': df['rating'].std(),
        'sparsity': 1 - (len(df) / (df['userId'].nunique() * df['itemId'].nunique())),
        'avg_ratings_per_user': df.groupby('userId').size().mean(),
        'avg_ratings_per_item': df.groupby('itemId').size().mean(),
    }

    logger.info("Dataset Statistics:")
    for key, value in stats.items():
        if isinstance(value, float):
            logger.info(f"  {key}: {value:.4f}")
        else:
            logger.info(f"  {key}: {value:,}")

    return stats


def split_train_test(df: pd.DataFrame, test_size: float = 0.2, random_state: int = 42):
    """Split into train and test sets."""
    train_df, test_df = train_test_split(
        df,
        test_size=test_size,
        random_state=random_state,
        stratify=None
    )

    logger.info(f"Train set: {len(train_df):,} records")
    logger.info(f"Test set: {len(test_df):,} records")

    return train_df, test_df


def save_output(df: pd.DataFrame, output_path: str):
    """Save cleaned data as CSV ready for HDFS upload."""
    output_dir = Path(output_path).parent
    output_dir.mkdir(parents=True, exist_ok=True)

    # Hadoop-friendly format: no header, no index
    df[['userId', 'itemId', 'rating']].to_csv(
        output_path,
        index=False,
        header=False
    )
    logger.info(f"Saved to {output_path}")


def main():
    parser = argparse.ArgumentParser(description='Preprocess rating data for Hadoop')
    parser.add_argument('--input', required=True, help='Input CSV path')
    parser.add_argument('--output-dir', default='./data/processed', help='Output directory')
    parser.add_argument('--test-size', type=float, default=0.2, help='Test set fraction')
    args = parser.parse_args()

    # Pipeline
    df = load_ratings(args.input)
    df = clean_ratings(df)
    stats = compute_statistics(df)

    train_df, test_df = split_train_test(df, test_size=args.test_size)

    save_output(train_df, f"{args.output_dir}/train_ratings.csv")
    save_output(test_df, f"{args.output_dir}/test_ratings.csv")

    logger.info("Preprocessing complete!")


if __name__ == '__main__':
    main()
