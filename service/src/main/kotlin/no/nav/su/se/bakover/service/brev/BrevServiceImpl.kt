package no.nav.su.se.bakover.service.brev

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import dokument.domain.BrevCommand
import dokument.domain.Dokument
import dokument.domain.DokumentPdf
import dokument.domain.DokumentRepo
import dokument.domain.KunneIkkeLageDokument
import dokument.domain.PensjonPdfByggerKlient
import dokument.domain.brev.BrevService
import dokument.domain.brev.FantIkkeDokument
import dokument.domain.brev.HentDokumenterForIdType
import dokument.domain.forsteside.ForstesideGeneratorService
import dokument.domain.generer.PersonaliaPdfInnhold
import dokument.domain.generer.SammenslåPdf
import no.nav.su.se.bakover.client.stubs.person.IdentClientStub.hentNavnForNavIdent
import no.nav.su.se.bakover.common.SU_SE_BAKOVER_CONSUMER_ID
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.domain.brev.dokumentMapper.tilDokument
import person.domain.IdentClient
import person.domain.PersonService
import java.time.Clock
import java.util.UUID

/**
 * TODO jah: Prøve å finne skillet/abstraksjonen mellom brev og dokument
 *  For domenet er brev mer spesifikt/beskrivende. Samtidig synes jeg det er helt greit å ha en litt bredere abstraksjon i persisteringslaget/klientlaget (Dokument)
 */
class BrevServiceImpl(
    // private val pdfGenerator: PdfGenerator,
    private val pdfByggerKlient: PensjonPdfByggerKlient,
    private val dokumentRepo: DokumentRepo,
    private val personService: PersonService,
    private val identClient: IdentClient,
    private val clock: Clock,
    private val forstesideGeneratorService: ForstesideGeneratorService,
) : BrevService {

    // basert på kommandotypen så avjøres typen av Metadata
    override fun lagDokumentPdf(
        command: BrevCommand,
        id: UUID,
    ): Either<KunneIkkeLageDokument, Dokument.UtenMetadata> = either {
        val (pdfBestilling, pdfInnhold) = when (command) {
            is BrevCommand.BrevUtenSignatur -> command.lagInnholdOgPdfBestilling(
                personalia = hentPersonalia(command).bind(),
            )

            is BrevCommand.MedSaksbehandler -> command.lagInnholdOgPdfBestilling(
                personalia = hentPersonalia(command).bind(),
                saksbehandler = hentNavnForNavIdent(command.saksbehandler).bind(),
            )

            is BrevCommand.MedSaksbehandlerOgAttestant -> command.lagInnholdOgPdfBestilling(
                personalia = hentPersonalia(command).bind(),
                saksbehandler = hentNavnForNavIdent(command.saksbehandler).bind(),
                attestant = hentNavnForNavIdent(command.attestant).bind(),
            )
        }
        return pdfByggerKlient.lagPdf(pdfBestilling).mapLeft {
            // TODO mer persis left
            KunneIkkeLageDokument.FeilVedGenereringAvPdf
        }.map { pdfA ->
            pdfA.tilDokument(
                id = id,
                command = command,
                pdfInnhold = pdfInnhold,
                clock = clock,
            )
        }
    }

    private fun hentPersonalia(command: BrevCommand): Either<KunneIkkeLageDokument.FeilVedHentingAvInformasjon, PersonaliaPdfInnhold> =
        personService.hentPersonMedSystembruker(command.fødselsnummer, command.sakstype).map {
            PersonaliaPdfInnhold.lagPersonalia(
                fødselsnummer = command.fødselsnummer,
                saksnummer = command.saksnummer,
                fornavn = it.navn.fornavn,
                etternavn = it.navn.etternavn,
                clock = clock,
            )
        }.mapLeft {
            // FeilVedHentingAvInformasjon.KunneIkkeHentePerson(it).left() TODO mer presis left
            KunneIkkeLageDokument.FeilVedHentingAvInformasjon
        }

    private fun hentNavnForNavIdent(ident: NavIdentBruker?): Either<KunneIkkeLageDokument.FeilVedHentingAvInformasjon, String> =
        when {
            ident == null -> "-".right()
            ident.navIdent == SU_SE_BAKOVER_CONSUMER_ID -> SU_SE_BAKOVER_CONSUMER_ID.right()
            else -> identClient.hentNavnForNavIdent(ident).mapLeft {
                // FeilVedHentingAvInformasjon.KunneIkkeHenteNavnForSaksbehandlerEllerAttestant(it) TODO mer presis left
                KunneIkkeLageDokument.FeilVedHentingAvInformasjon
            }
        }

    override fun lagDokumentMedForsideSomVedlegg(
        command: BrevCommand,
        id: UUID,
    ): Either<KunneIkkeLageDokument, Dokument.UtenMetadata> {
        return lagDokumentPdf(
            command = command,
            id = id,
        ).flatMap { dokument ->
            leggTilForsideSomVedlegg(
                pdf = dokument.generertDokument,
                brukerId = command.fødselsnummer.toString(),
                sakstype = command.sakstype,
            ).map { sammenslåttPdf ->
                when (dokument) {
                    is Dokument.UtenMetadata.Informasjon ->
                        dokument.medGenerertDokument(sammenslåttPdf)

                    is Dokument.UtenMetadata.Vedtak ->
                        dokument.copy(generertDokument = sammenslåttPdf)
                }
            }
        }
    }

    override fun hentDokumentPdf(id: UUID): Either<FantIkkeDokument, DokumentPdf> {
        return dokumentRepo.hentDokumentPdf(id)?.right() ?: FantIkkeDokument.left()
    }

    override fun lagreDokument(
        dokument: Dokument.MedMetadata,
        transactionContext: TransactionContext?,
    ) {
        dokumentRepo.lagre(dokument, transactionContext)
    }

    override fun hentDokumenterFor(hentDokumenterForIdType: HentDokumenterForIdType): List<Dokument> {
        return when (hentDokumenterForIdType) {
            is HentDokumenterForIdType.HentDokumenterForSak -> dokumentRepo.hentForSak(hentDokumenterForIdType.id)
            is HentDokumenterForIdType.HentDokumenterForSøknad -> dokumentRepo.hentForSøknad(hentDokumenterForIdType.id)
            is HentDokumenterForIdType.HentDokumenterForRevurdering -> dokumentRepo.hentForRevurdering(
                hentDokumenterForIdType.id,
            )

            is HentDokumenterForIdType.HentDokumenterForVedtak -> dokumentRepo.hentForVedtak(hentDokumenterForIdType.id)
            is HentDokumenterForIdType.HentDokumenterForHistoriskInfotrygdRevurdering -> dokumentRepo.hentForHistoriskRevurdering(
                hentDokumenterForIdType.id,
            )

            is HentDokumenterForIdType.HentDokumenterForKlage -> dokumentRepo.hentForKlage(hentDokumenterForIdType.id)
        }
    }

    override fun leggTilForsideSomVedlegg(
        pdf: PdfA,
        brukerId: String,
        sakstype: Sakstype,
    ): Either<KunneIkkeLageDokument, PdfA> {
        val førsteside = when (sakstype) {
            Sakstype.ALDER ->
                forstesideGeneratorService.genererForsideForEttersendingAlder(
                    brukerId = brukerId,
                )

            Sakstype.UFØRE ->
                forstesideGeneratorService.genererForsideForEttersendingUføre(
                    brukerId = brukerId,
                )
        }
        return førsteside
            .mapLeft {
                KunneIkkeLageDokument.FeilVedGenereringAvForside
            }
            .flatMap { response ->
                SammenslåPdf.leggTilVedlegg(
                    dokument = pdf,
                    vedlegg = response.foersteside,
                ).mapLeft {
                    KunneIkkeLageDokument.FeilVedSammenslåingAvPdfOgVedlegg
                }
            }
    }
}
