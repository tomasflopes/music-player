package dev.tomasflopes.musicplayer.debug.writespike

import javax.inject.Inject

class SpikeRunnerFactory
    @Inject
    constructor(
        private val disk: SafSpikeDisk,
        private val consent: ConsentBroker,
        private val index: MediaStoreSpikeIndex,
        private val work: AppBackgroundWork,
    ) {
        fun create(progress: (String) -> Unit = {}) = SpikeRunner(disk, consent, index, work, progress = progress)
    }
