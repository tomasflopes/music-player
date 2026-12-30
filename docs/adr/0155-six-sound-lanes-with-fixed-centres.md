# 0155: Six sound lanes with fixed centres shipped in the app

Date: 2026-12-30 · Status: proposed

Context: the library is one continuous cloud (silhouette 0.127 with 6 groups, 0.118 with the
columns shuffled); 6 is the largest number of groups that comes out the same on each run
(0.98; 8 gives 0.77). Lanes need the same meaning from day to day.
Decision: six centres as constants (`LaneConfig`), over the seven space dimensions and the
loudness level. A song is in the lane of its nearest centre. The centres belong to profiler
version 1; with another active version there are no lanes.
Alternatives: grouping on the phone; grouping again each night.
Consequence: new centres are a deliberate release. About 1 % of songs near a border may change
lane as the library grows.
