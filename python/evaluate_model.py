"""
Model Evaluation for Distributed ALS Recommender

Computes performance metrics:
- MAE (Mean Absolute Error)
- RMSE (Root Mean Squared Error)
- Precision@K, Recall@K
- F1-Score

Compares ALS predictions against test set ground truth.

Author: P Akhil
"""

import pandas as pd
import numpy as np
from sklearn.metrics import mean_absolute_error, mean_squared_error
from pathlib import Path
import argparse
import logging

logging.basicConfig(level=logging.INFO, format='%(asctime)s [%(levelname)s] %(message)s')
logger = logging.getLogger(__name__)


def load_predictions(predictions_path: str) -> pd.DataFrame:
    """Load ALS predictions from HDFS output."""
    logger.info(f"Loading predictions from {predictions_path}")

    # Mahout outputs may have multiple part files
    pred_dir = Path(predictions_path)
    if pred_dir.is_dir():
        all_files = list(pred_dir.glob("part-*"))
        df = pd.concat([pd.read_csv(f, header=None, names=['userId', 'itemId', 'prediction']) for f in all_files])
    else:
        df = pd.read_csv(predictions_path, header=None, names=['userId', 'itemId', 'prediction'])

    logger.info(f"Loaded {len(df):,} predictions")
    return df


def load_test_set(test_path: str) -> pd.DataFrame:
    """Load test set ground truth."""
    df = pd.read_csv(test_path, header=None, names=['userId', 'itemId', 'actual'])
    logger.info(f"Loaded {len(df):,} test records")
    return df


def compute_regression_metrics(merged_df: pd.DataFrame) -> dict:
    """Compute MAE and RMSE."""
    actual = merged_df['actual'].values
    predicted = merged_df['prediction'].values

    mae = mean_absolute_error(actual, predicted)
    rmse = np.sqrt(mean_squared_error(actual, predicted))

    metrics = {
        'MAE': mae,
        'RMSE': rmse,
        'num_predictions': len(merged_df),
    }
    return metrics


def compute_topk_metrics(test_df: pd.DataFrame, pred_df: pd.DataFrame, k: int = 10) -> dict:
    """Compute Precision@K and Recall@K."""
    threshold = 4.0  # Items rated >= 4 are considered "relevant"

    precision_scores = []
    recall_scores = []

    user_groups = pred_df.groupby('userId')

    for user_id, user_preds in user_groups:
        # Top-K predictions for this user
        top_k = user_preds.nlargest(k, 'prediction')

        # Actual relevant items for this user
        actual_relevant = test_df[
            (test_df['userId'] == user_id) &
            (test_df['actual'] >= threshold)
        ]['itemId'].values

        if len(actual_relevant) == 0:
            continue

        recommended = top_k['itemId'].values
        hits = np.intersect1d(recommended, actual_relevant)

        precision = len(hits) / k if k > 0 else 0
        recall = len(hits) / len(actual_relevant) if len(actual_relevant) > 0 else 0

        precision_scores.append(precision)
        recall_scores.append(recall)

    avg_precision = np.mean(precision_scores) if precision_scores else 0
    avg_recall = np.mean(recall_scores) if recall_scores else 0
    f1 = 2 * (avg_precision * avg_recall) / (avg_precision + avg_recall) if (avg_precision + avg_recall) > 0 else 0

    return {
        f'Precision@{k}': avg_precision,
        f'Recall@{k}': avg_recall,
        f'F1@{k}': f1,
        'num_users_evaluated': len(precision_scores),
    }


def main():
    parser = argparse.ArgumentParser(description='Evaluate ALS recommender model')
    parser.add_argument('--predictions', required=True, help='Path to ALS predictions')
    parser.add_argument('--test', required=True, help='Path to test set')
    parser.add_argument('--k', type=int, default=10, help='K for Precision@K, Recall@K')
    args = parser.parse_args()

    # Load data
    pred_df = load_predictions(args.predictions)
    test_df = load_test_set(args.test)

    # Merge for regression metrics
    merged = pd.merge(pred_df, test_df, on=['userId', 'itemId'], how='inner')
    logger.info(f"Matched {len(merged):,} predictions with actual ratings")

    # Compute metrics
    reg_metrics = compute_regression_metrics(merged)
    topk_metrics = compute_topk_metrics(test_df, pred_df, k=args.k)

    # Combined report
    logger.info("=" * 50)
    logger.info("MODEL EVALUATION RESULTS")
    logger.info("=" * 50)
    for metric, value in {**reg_metrics, **topk_metrics}.items():
        if isinstance(value, float):
            logger.info(f"  {metric}: {value:.4f}")
        else:
            logger.info(f"  {metric}: {value:,}")
    logger.info("=" * 50)


if __name__ == '__main__':
    main()
