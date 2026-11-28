package com.chp.invoice.document;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** การจับคู่เอกสารกับผู้ออก/ผู้เสนอราคา สำหรับเลขรันแยกรายบริษัท (ข้อมูลสมมุติ) */
class DocumentOwnerTest {

    @Test
    void sameTaxId_isTheSameOwner_evenIfTheNameIsWrittenDifferently() {
        DocumentOwner owner = new DocumentOwner("0-1055-00000-01-1", "บริษัท ก จำกัด");
        assertThat(owner.owns("0105500000011", "บจก. ก")).isTrue();
        // ชื่อเดียวกันแต่เลขผู้เสียภาษีคนละเลข = คนละราย
        assertThat(owner.owns("0105500000099", "บริษัท ก จำกัด")).isFalse();
    }

    @Test
    void withoutTaxIdOnEitherSide_theNameDecides_ignoringSpacesAndCase() {
        DocumentOwner owner = new DocumentOwner("", "  Somchai   Co  ");
        assertThat(owner.owns("0105500000011", "somchai co")).isTrue();
        assertThat(owner.owns(null, "somchai co.")).isFalse();
        assertThat(new DocumentOwner("0105500000011", "สมชาย").owns(null, " สมชาย ")).isTrue();
    }

    @Test
    void noOwnerGiven_ownsEveryDocument_likeBefore() {
        DocumentOwner anyone = new DocumentOwner(null, "  ");
        assertThat(anyone.isAnyone()).isTrue();
        assertThat(anyone.owns("0105500000011", "ใครก็ได้")).isTrue();
        assertThat(anyone.owns(null, null)).isTrue();
    }

    @Test
    void aNamedOwner_neverOwnsDocumentsWithoutAName() {
        assertThat(new DocumentOwner(null, "บริษัท ก จำกัด").owns(null, null)).isFalse();
    }
}
