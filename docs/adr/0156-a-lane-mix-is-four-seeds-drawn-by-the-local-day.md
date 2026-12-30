# 0156: A lane's daily mix is four seeds drawn by the local day

Date: 2026-12-30 · Status: proposed

Context: a lane holds too many songs to play as it is, and it should sound new each day.
Decision: four seeds drawn with the local day and lane as the random seed (two enjoyed, two
distinct, only rows from before the day count), played by `MixEngine` over the lane's songs
only. Four of the six lanes show; in a three-day cycle each rests once.
Builds on 0076 and 0144.
Alternatives: the lane's songs by taste score; all six lanes every day.
Consequence: the same seeds all day, also after midnight for a queue started before it. A
change of library may change the seeds of a day.
