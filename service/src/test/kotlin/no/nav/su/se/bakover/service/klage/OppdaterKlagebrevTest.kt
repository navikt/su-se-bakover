
package no.nav.su.se.bakover.service.klage

import arrow.core.left
import arrow.core.right
import behandling.klage.domain.KlageId
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.domain.klage.Klage
import no.nav.su.se.bakover.domain.klage.KlageTilAttestering
import no.nav.su.se.bakover.domain.klage.KunneIkkeOppdatereKlagebrev
import no.nav.su.se.bakover.test.avvistKlageTilAttestering
import no.nav.su.se.bakover.test.iverksattAvvistKlage
import no.nav.su.se.bakover.test.opprettetKlage
import no.nav.su.se.bakover.test.oversendtKlage
import no.nav.su.se.bakover.test.vurdertKlageTilAttestering
import org.junit.jupiter.api.Test
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import java.util.UUID

internal class OppdaterKlagebrevTest {

    @Test
    fun `brevredigering håndterer vellykket og avvist lagring`() {
        val nyTekst = "Rettet brevtekst"
        val attestant = NavIdentBruker.Attestant("annen-attestant")
        val klager = listOf<KlageTilAttestering>(
            avvistKlageTilAttestering().second,
            vurdertKlageTilAttestering().second,
        )

        klager.forEach { klage ->
            listOf(true, false).forEach { lagringLykkes ->
                withClue("${klage::class.simpleName}, lagringLykkes=$lagringLykkes") {
                    val mocks = KlageServiceMocks(
                        klageRepoMock = mock {
                            on { hentKlage(eq(klage.id)) } doReturn klage
                            on {
                                oppdaterFritekstTilBrev(
                                    eq(klage),
                                    eq(nyTekst),
                                    anyOrNull(),
                                )
                            } doReturn lagringLykkes
                        },
                    )

                    val resultat = mocks.service.oppdaterFritekstTilBrev(
                        sakId = klage.sakId,
                        klageId = klage.id,
                        attestant = attestant,
                        fritekst = nyTekst,
                    )

                    if (lagringLykkes) {
                        resultat shouldBe klage.oppdaterFritekstTilBrev(nyTekst).right()
                    } else {
                        resultat shouldBe
                            KunneIkkeOppdatereKlagebrev.KlagenErEndret.left()
                    }

                    verify(mocks.klageRepoMock).hentKlage(klage.id)
                    verify(mocks.klageRepoMock).oppdaterFritekstTilBrev(
                        eq(klage),
                        eq(nyTekst),
                        anyOrNull(),
                    )
                    verify(mocks.klageRepoMock).defaultTransactionContext()
                    mocks.verifyNoMoreInteractions()
                }
            }
        }
    }

    @Test
    fun `håndhever at saksbehandler og attestant skal være ulike personer også ved brevredigering`() {
        val nyTekst = "Rettet brevtekst"
        val klager = listOf<KlageTilAttestering>(
            avvistKlageTilAttestering().second,
            vurdertKlageTilAttestering().second,
        )

        klager.forEach { klage ->
            val mocks = KlageServiceMocks(
                klageRepoMock = mock {
                    on { hentKlage(eq(klage.id)) } doReturn klage
                },
            )
            val attestant = NavIdentBruker.Attestant(
                klage.saksbehandler.navIdent,
            )

            val resultat = mocks.service.oppdaterFritekstTilBrev(
                sakId = klage.sakId,
                klageId = klage.id,
                attestant = attestant,
                fritekst = nyTekst,
            )

            resultat shouldBe KunneIkkeOppdatereKlagebrev
                .AttestantOgSaksbehandlerKanIkkeVæreSammePerson.left()

            verify(mocks.klageRepoMock).hentKlage(klage.id)
            mocks.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `kan ikke oppdatere brevtekst på en annen sak`() {
        val klage = vurdertKlageTilAttestering().second
        val annenSakId = UUID.randomUUID()
        val attestant = NavIdentBruker.Attestant("annen-attestant")
        val nyTekst = "Rettet brevtekst"
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentKlage(eq(klage.id)) } doReturn klage
            },
        )

        val resultat = mocks.service.oppdaterFritekstTilBrev(
            sakId = annenSakId,
            klageId = klage.id,
            attestant = attestant,
            fritekst = nyTekst,
        )

        resultat shouldBe KunneIkkeOppdatereKlagebrev.FantIkkeKlage.left()

        verify(mocks.klageRepoMock).hentKlage(klage.id)
        mocks.verifyNoMoreInteractions()
    }

    @Test
    fun `kan ikke redigere klagebrev utenfor attestering`() {
        val nyTekst = "Rettet brevtekst"
        val attestant = NavIdentBruker.Attestant("annen-attestant")
        val klager = listOf<Klage>(
            opprettetKlage().second,
            oversendtKlage().second,
            iverksattAvvistKlage().second,
        )

        klager.forEach { klage ->
            val mocks = KlageServiceMocks(
                klageRepoMock = mock {
                    on { hentKlage(eq(klage.id)) } doReturn klage
                },
            )

            val resultat = mocks.service.oppdaterFritekstTilBrev(
                sakId = klage.sakId,
                klageId = klage.id,
                attestant = attestant,
                fritekst = nyTekst,
            )

            resultat shouldBe KunneIkkeOppdatereKlagebrev
                .UgyldigTilstand(klage::class).left()

            verify(mocks.klageRepoMock).hentKlage(klage.id)
            mocks.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `kan ikke oppdatere brevtekst når klagen ikke finnes`() {
        val klageId = KlageId.generer()
        val sakId = UUID.randomUUID()
        val attestant = NavIdentBruker.Attestant("annen-attestant")
        val nyTekst = "Rettet brevtekst"
        val mocks = KlageServiceMocks(
            klageRepoMock = mock {
                on { hentKlage(eq(klageId)) } doReturn null
            },
        )

        val resultat = mocks.service.oppdaterFritekstTilBrev(
            sakId = sakId,
            klageId = klageId,
            attestant = attestant,
            fritekst = nyTekst,
        )

        resultat shouldBe KunneIkkeOppdatereKlagebrev.FantIkkeKlage.left()

        verify(mocks.klageRepoMock).hentKlage(klageId)
        mocks.verifyNoMoreInteractions()
    }
}
