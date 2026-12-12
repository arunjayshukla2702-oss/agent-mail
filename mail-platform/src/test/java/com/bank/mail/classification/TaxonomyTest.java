package com.bank.mail.classification;

import com.bank.mail.classification.domain.Taxonomy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TaxonomyTest {

    @Test
    void hasAllThirtyTwoCodes() {
        assertThat(Taxonomy.CODES).hasSize(32);
        assertThat(Taxonomy.isValid("CARD_BLOCK")).isTrue();
        assertThat(Taxonomy.isValid("REWARDS")).isFalse();
    }

    @Test
    void repairsNearMissLabelsFromLlm() {
        assertThat(Taxonomy.normalise("REWARDS")).isEqualTo("REWARD_POINTS");
        assertThat(Taxonomy.normalise("reward points")).isEqualTo("REWARD_POINTS");
        assertThat(Taxonomy.normalise("DISPUTE")).isEqualTo("TRANSACTION_DISPUTE");
        assertThat(Taxonomy.normalise("card-block")).isEqualTo("CARD_BLOCK");
        assertThat(Taxonomy.normalise("FRAUD")).isEqualTo("FRAUD_REPORTING");
    }

    @Test
    void unknownLabelsFallToUnclassified() {
        assertThat(Taxonomy.normalise("SOMETHING_ELSE")).isEqualTo("OTHER_UNCLASSIFIED");
        assertThat(Taxonomy.normalise(null)).isEqualTo("OTHER_UNCLASSIFIED");
        assertThat(Taxonomy.normalise("  ")).isEqualTo("OTHER_UNCLASSIFIED");
    }
}
