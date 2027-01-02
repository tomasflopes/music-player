# 0188: Mixes have fixed drawings instead of covers

Date: 2027-01-02 · Status: proposed

**Context.** A mix showed the cover of one of its songs: it changed daily, looked like that record and said nothing about the sound.
**Decision.** Each fixed mix id has one drawing and a ground, mid and light colour: 1 to 6 for today's mixes (`Lane.id`), 11 to 18 for the style mixes. The drawing is Compose code on a 200 x 200 field, scaled to fill and clipped. An unknown id gets a plain ground. On Home a drawing stands for a sound, a photo for a person and a cover for a record.
**Alternatives.** Bundled images: larger and blurred at other sizes. Generated art per mix: nothing to recognise from one day to the next.
**Consequences.** A new mix needs a drawing and colours, or it stays plain.
