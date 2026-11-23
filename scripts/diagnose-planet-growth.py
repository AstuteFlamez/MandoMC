#!/usr/bin/env python3
"""Measure apparent planet width in a client recording. Requires opencv-python-headless and numpy.

Example: python scripts/diagnose-planet-growth.py flight.mp4 tatooine --start 10 --end 12 --csv widths.csv
Times are seconds from the first video frame. Choose the exterior approach while the icon is visible.
"""
import argparse
import csv
from dataclasses import dataclass
from pathlib import Path

import cv2
import numpy as np


@dataclass
class Measurement:
    width: float
    diameter: np.ndarray
    landmarks: dict[int, np.ndarray]


def measure(detector, reference, frame):
    # Half resolution still resolves the artwork and suppresses enlarged texel edges.
    small = cv2.resize(frame, None, fx=0.5, fy=0.5, interpolation=cv2.INTER_AREA)
    gray = cv2.cvtColor(small, cv2.COLOR_BGR2GRAY)
    points, descriptors = detector.detectAndCompute(gray, None)
    if descriptors is None or len(descriptors) < 2:
        return None
    ref_points, ref_descriptors, diameter = reference
    pairs = cv2.BFMatcher().knnMatch(ref_descriptors, descriptors, k=2)
    matches = [a for a, b in pairs if a.distance < 0.78 * b.distance]
    if len(matches) < 12:
        return None
    source = np.float32([ref_points[m.queryIdx].pt for m in matches])
    target = np.float32([points[m.trainIdx].pt for m in matches])
    # The ship can occlude the disc and the rim can leave the frame. Fit to the flat
    # artwork itself using distributed landmarks, then project its horizontal diameter.
    matrix, mask = cv2.findHomography(source, target, cv2.RANSAC, 2.0)
    if matrix is None:
        return None
    support = source[mask.ravel() != 0]
    if len(support) < 12 or cv2.contourArea(cv2.convexHull(support)) < 0.035 * diameter ** 2:
        return None
    ends = np.float32([[[0, diameter / 2], [diameter, diameter / 2]]])
    left, right = cv2.perspectiveTransform(ends, matrix)[0]
    width = np.linalg.norm(right - left) * frame.shape[1] / small.shape[1]
    landmarks = {match.queryIdx: point for match, point, good in zip(matches, target, mask.ravel()) if good}
    return Measurement(float(width), right - left, landmarks)


def relative_growth(previous, current):
    # Use the same visible ink in both frames. Extrapolating the rim independently
    # in two frames is noisy when the rim is already outside the viewport.
    common = previous.landmarks.keys() & current.landmarks.keys()
    if len(common) < 8:
        return None
    old = np.float32([previous.landmarks[k] for k in common])
    new = np.float32([current.landmarks[k] for k in common])
    affine, mask = cv2.estimateAffine2D(old, new, ransacReprojThreshold=1)
    if affine is None or mask.sum() < 8:
        return None
    return np.linalg.norm(affine[:, :2] @ previous.diameter) / np.linalg.norm(previous.diameter)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('video', type=Path)
    parser.add_argument('planet', choices=['mandalore', 'tatooine'])
    parser.add_argument('--start', required=True, type=float)
    parser.add_argument('--end', required=True, type=float)
    parser.add_argument('--csv', type=Path)
    args = parser.parse_args()
    if not 0 <= args.start < args.end:
        parser.error('Choose an increasing, nonnegative time window.')
    cv2.setRNGSeed(0)
    cv2.setNumThreads(2)
    detector = cv2.SIFT_create(nfeatures=1800, contrastThreshold=0.012)
    art = Path(__file__).resolve().parents[1] / 'resource-pack/src/assets/mandomc/textures/font/flight'
    icon = cv2.imread(str(art / (args.planet + '.png')), cv2.IMREAD_UNCHANGED)
    keypoints, descriptors = detector.detectAndCompute(
        cv2.cvtColor(icon, cv2.COLOR_BGRA2GRAY), cv2.erode(icon[:, :, 3], np.ones((9, 9), np.uint8)))
    reference = keypoints, descriptors, icon.shape[1]
    video = cv2.VideoCapture(str(args.video))
    if not video.isOpened():
        parser.error(f'Could not open {args.video}')
    rows = []
    speeds = []
    previous = None
    try:
        while True:
            ok, frame = video.read()
            if not ok:
                break
            t = video.get(cv2.CAP_PROP_POS_MSEC) / 1000
            if t < args.start:
                continue
            if t > args.end:
                break
            result = measure(detector, reference, frame)
            if result is None:
                rows.append((t, None, 0, None))
                previous = None
                continue
            rate = None
            if previous and t > previous[0]:
                ratio = relative_growth(previous[1], result)
                if ratio is not None and ratio > 0:
                    rate = 100 * np.expm1(np.log(ratio) / (60 * (t - previous[0])))
                    speeds.append((rate, t))
            rows.append((t, result.width, len(result.landmarks), rate))
            previous = (t, result)
    finally:
        video.release()
    if args.csv:
        with args.csv.open('w', newline='') as out:
            writer = csv.writer(out)
            writer.writerow(('time_s', 'projected_width_px', 'inlier_landmarks', 'growth_pct_per_60hz_frame'))
            writer.writerows(rows)
    print(f'{sum(row[1] is not None for row in rows)}/{len(rows)} frames tracked')
    if len(speeds) < 3:
        parser.exit(1, 'Insufficient consecutive matches. Check the planet and the time window.\n')
    peak, at = max(speeds)
    contractions = sum(speed < -1 for speed, _ in speeds)
    print(f'{contractions}/{len(speeds)} tracked intervals contracted by more than 1% per 1/60 s')
    print(f'Median growth per 1/60 s {np.median([s for s, _ in speeds]):.2f}%, '
          f'peak {peak:.2f}% at {at:.3f} s')


if __name__ == '__main__':
    main()
