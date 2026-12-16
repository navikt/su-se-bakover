package no.nav.su.se.bakover.service.søknadsbehandling

import arrow.core.left
import arrow.core.right
import dokument.domain.Dokument
import dokument.domain.KunneIkkeLageDokument
import dokument.domain.brev.BrevService
import dokument.domain.generer.bygger.Satsoversikt
import dokument.domain.generer.bygger.SatsperiodeBrev
import io.kotest.matchers.shouldBe
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.brev.command.SøknadsbehandlingBrevCommand
import no.nav.su.se.bakover.domain.fritekst.Fritekst
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.fritekst.FritekstType
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingRepo
import no.nav.su.se.bakover.domain.søknadsbehandling.VilkårsvurdertSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.brev.utkast.BrevutkastForSøknadsbehandlingCommand
import no.nav.su.se.bakover.domain.søknadsbehandling.brev.utkast.KunneIkkeGenerereBrevutkastForSøknadsbehandling
import no.nav.su.se.bakover.test.argThat
import no.nav.su.se.bakover.test.attestant
import no.nav.su.se.bakover.test.fixedTidspunkt
import no.nav.su.se.bakover.test.minimumPdfAzeroPadded
import no.nav.su.se.bakover.test.nySøknadsbehandlingMedStønadsperiode
import no.nav.su.se.bakover.test.søknadsbehandlingTilAttesteringInnvilget
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import satser.domain.Satsgrunn
import satser.domain.Satskategori
import java.time.LocalDate

internal class SøknadsbehandlingServiceBrevTest {
    private val tilAttesteringInnvilget = søknadsbehandlingTilAttesteringInnvilget().second
    private val uavklart = nySøknadsbehandlingMedStønadsperiode().second

    @Test
    fun `svarer med feil hvis vi ikke finner person`() {
        val brevServiceMock = mock<BrevService> {
            on { lagDokumentPdf(any(), anyOrNull()) } doReturn KunneIkkeLageDokument.FantIkkePerson.left()
        }
        val søknadsbehandlingRepoMock = mock<SøknadsbehandlingRepo> {
            on { hent(any()) } doReturn tilAttesteringInnvilget
        }

        val fritekstServiceMock = mock<FritekstService> {
            on {
                hentFritekst(any(), any(), anyOrNull())
            } doReturn Fritekst(
                referanseId = tilAttesteringInnvilget.id.value,
                type = FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                fritekst = "",
            ).right()
        }

        SøknadsbehandlingServiceAndMocks(
            brevService = brevServiceMock,
            søknadsbehandlingRepo = søknadsbehandlingRepoMock,
            fritekstService = fritekstServiceMock,
        ).let {
            it.søknadsbehandlingService.genererBrevutkast(
                BrevutkastForSøknadsbehandlingCommand.ForAttestant(
                    søknadsbehandlingId = tilAttesteringInnvilget.id,
                    utførtAv = attestant,
                ),
            ) shouldBe KunneIkkeGenerereBrevutkastForSøknadsbehandling.UnderliggendeFeil(
                KunneIkkeLageDokument.FantIkkePerson,
            ).left()

            verify(it.brevService).lagDokumentPdf(any(), anyOrNull())
            verify(it.søknadsbehandlingRepo).hent(tilAttesteringInnvilget.id)
            verify(it.fritekstService).hentFritekst(
                any(),
                any(),
                anyOrNull(),
            )
            it.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `svarer med feil hvis vi ikke finner navn på attestant eller saksbehandler`() {
        val brevServiceMock = mock<BrevService> {
            on { lagDokumentPdf(any(), anyOrNull()) } doReturn KunneIkkeLageDokument.FantIkkePerson.left()
        }
        val søknadsbehandlingRepoMock = mock<SøknadsbehandlingRepo> {
            on { hent(any()) } doReturn tilAttesteringInnvilget
        }
        val fritekstServiceMock = mock<FritekstService> {
            on {
                hentFritekst(any(), any(), anyOrNull())
            } doReturn Fritekst(
                referanseId = tilAttesteringInnvilget.id.value,
                type = FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                fritekst = "",
            ).right()
        }
        SøknadsbehandlingServiceAndMocks(
            brevService = brevServiceMock,
            søknadsbehandlingRepo = søknadsbehandlingRepoMock,
            fritekstService = fritekstServiceMock,
        ).let {
            it.søknadsbehandlingService.genererBrevutkast(
                BrevutkastForSøknadsbehandlingCommand.ForAttestant(
                    søknadsbehandlingId = tilAttesteringInnvilget.id,
                    utførtAv = attestant,
                ),
            ) shouldBe KunneIkkeGenerereBrevutkastForSøknadsbehandling.UnderliggendeFeil(
                KunneIkkeLageDokument.FantIkkePerson,
            ).left()
            verify(it.brevService).lagDokumentPdf(any(), anyOrNull())
            verify(it.søknadsbehandlingRepo).hent(tilAttesteringInnvilget.id)
            verify(it.fritekstService).hentFritekst(
                any(),
                any(),
                anyOrNull(),
            )
            it.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `svarer med feil hvis generering av pdf feiler`() {
        val underliggendeFeil = KunneIkkeLageDokument.FeilVedGenereringAvPdf
        val brevServiceMock = mock<BrevService> {
            on { lagDokumentPdf(any(), anyOrNull()) } doReturn underliggendeFeil.left()
        }
        val søknadsbehandlingRepoMock = mock<SøknadsbehandlingRepo> {
            on { hent(any()) } doReturn tilAttesteringInnvilget
        }

        val fritekstServiceMock = mock<FritekstService> {
            on {
                hentFritekst(any(), any(), anyOrNull())
            } doReturn Fritekst(
                referanseId = tilAttesteringInnvilget.id.value,
                type = FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                fritekst = "",
            ).right()
        }

        SøknadsbehandlingServiceAndMocks(
            brevService = brevServiceMock,
            søknadsbehandlingRepo = søknadsbehandlingRepoMock,
            fritekstService = fritekstServiceMock,
        ).let {
            it.søknadsbehandlingService.genererBrevutkast(
                BrevutkastForSøknadsbehandlingCommand.ForAttestant(
                    søknadsbehandlingId = tilAttesteringInnvilget.id,
                    utførtAv = attestant,
                ),
            ) shouldBe KunneIkkeGenerereBrevutkastForSøknadsbehandling.UnderliggendeFeil(underliggendeFeil).left()
            verify(it.brevService).lagDokumentPdf(any(), anyOrNull())
            verify(it.søknadsbehandlingRepo).hent(tilAttesteringInnvilget.id)
            verify(it.fritekstService).hentFritekst(
                any(),
                any(),
                anyOrNull(),
            )
            it.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `svarer med PdfA dersom alt går fint`() {
        val generertDokument = minimumPdfAzeroPadded()
        val dokumentUtenMetadata = Dokument.UtenMetadata.Vedtak(
            opprettet = fixedTidspunkt,
            tittel = "tittel1",
            generertDokument = generertDokument,
        )
        val brevServiceMock = mock<BrevService> {
            on { lagDokumentPdf(any(), anyOrNull()) } doReturn dokumentUtenMetadata.right()
        }
        val søknadsbehandlingRepoMock = mock<SøknadsbehandlingRepo> {
            on { hent(any()) } doReturn tilAttesteringInnvilget
        }

        val fritekstServiceMock = mock<FritekstService> {
            on {
                hentFritekst(any(), any(), anyOrNull())
            } doReturn Fritekst(
                referanseId = tilAttesteringInnvilget.id.value,
                type = FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                fritekst = "",
            ).right()
        }
        SøknadsbehandlingServiceAndMocks(
            brevService = brevServiceMock,
            søknadsbehandlingRepo = søknadsbehandlingRepoMock,
            fritekstService = fritekstServiceMock,
        ).let {
            it.søknadsbehandlingService.genererBrevutkast(
                BrevutkastForSøknadsbehandlingCommand.ForAttestant(
                    søknadsbehandlingId = tilAttesteringInnvilget.id,
                    utførtAv = attestant,
                ),
            ) shouldBe Pair(generertDokument, tilAttesteringInnvilget.fnr).right()
            verify(it.brevService).lagDokumentPdf(
                argThat {
                    it shouldBe SøknadsbehandlingBrevCommand.Innvilgelse(
                        fødselsnummer = tilAttesteringInnvilget.fnr,
                        saksnummer = tilAttesteringInnvilget.saksnummer,
                        beregning = tilAttesteringInnvilget.beregning,
                        harEktefelle = false,
                        forventetInntektStørreEnn0 = false,
                        saksbehandler = tilAttesteringInnvilget.saksbehandler,
                        attestant = attestant,
                        fritekst = "",
                        satsoversikt = Satsoversikt(
                            listOf(
                                SatsperiodeBrev(
                                    periode = Periode.create(LocalDate.of(2021, 1, 1), LocalDate.of(2021, 12, 31)),
                                    kategori = Satskategori.HØY,
                                    satsBeløp = 20946,
                                    satsGrunn = Satsgrunn.ENSLIG,
                                ),
                            ),
                        ),
                        sakstype = Sakstype.UFØRE,
                    )
                },
                anyOrNull(),
            )
            verify(it.søknadsbehandlingRepo).hent(tilAttesteringInnvilget.id)
            verify(it.fritekstService).hentFritekst(any(), any(), anyOrNull())
            it.verifyNoMoreInteractions()
        }
    }

    @Test
    fun `kaster exception hvis det ikke er mulig å opprette brev for aktuell behandling`() {
        SøknadsbehandlingServiceAndMocks(
            søknadsbehandlingRepo = mock<SøknadsbehandlingRepo> {
                on { hent(any()) } doReturn uavklart
            },
            fritekstService = mock<FritekstService> {
                on {
                    hentFritekst(any(), any(), anyOrNull())
                } doReturn Fritekst(
                    referanseId = uavklart.id.value,
                    type = FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                    fritekst = "",
                ).right()
            },
        ).let {
            it.søknadsbehandlingService.genererBrevutkast(
                BrevutkastForSøknadsbehandlingCommand.ForAttestant(
                    søknadsbehandlingId = uavklart.id,
                    utførtAv = attestant,
                ),
            ) shouldBe KunneIkkeGenerereBrevutkastForSøknadsbehandling.UgyldigTilstand(
                fra = VilkårsvurdertSøknadsbehandling.Uavklart::class,
            ).left()
            verify(it.søknadsbehandlingRepo).hent(uavklart.id)
            it.verifyNoMoreInteractions()
        }
    }
}
