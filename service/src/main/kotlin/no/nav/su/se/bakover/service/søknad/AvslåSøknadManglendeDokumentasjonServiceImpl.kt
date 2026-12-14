package no.nav.su.se.bakover.service.søknad

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import behandling.søknadsbehandling.domain.avslag.Avslag
import dokument.domain.KunneIkkeLageDokument
import dokument.domain.brev.BrevService
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.tid.zoneIdOslo
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.brev.command.IverksettSøknadsbehandlingDokumentCommand
import no.nav.su.se.bakover.domain.oppgave.ALLEREDE_FERDIGSTILT
import no.nav.su.se.bakover.domain.oppgave.OppdaterOppgaveInfo
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.IverksattAvslåttSøknadsbehandlingResponse
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.IverksettSøknadsbehandlingService
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.AvslagSøknadCmd
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.KunneIkkeAvslåSøknad
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.avslåSøknad
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import person.domain.PersonService
import satser.domain.SatsFactory
import vilkår.common.domain.Avslagsgrunn
import vilkår.formue.domain.FormuegrenserFactory
import økonomi.application.utbetaling.UtbetalingService
import java.time.Clock

class AvslåSøknadManglendeDokumentasjonServiceImpl(
    private val clock: Clock,
    private val sakService: SakService,
    private val satsFactory: SatsFactory,
    private val formuegrenserFactory: FormuegrenserFactory,
    private val iverksettSøknadsbehandlingService: IverksettSøknadsbehandlingService,
    private val utbetalingService: UtbetalingService,
    private val brevService: BrevService,
    private val oppgaveService: OppgaveService,
    private val personService: PersonService,
    private val sakStatistikkService: SakStatistikkService,
) : AvslåSøknadManglendeDokumentasjonService {

    private val log: Logger = LoggerFactory.getLogger(this::class.java)

    override fun avslå(
        command: AvslagSøknadCmd,
    ): Either<KunneIkkeAvslåSøknad, Sak> {
        val sak = sakService.hentSakForSøknad(command.søknadId).getOrElse {
            throw IllegalArgumentException("Fant ikke søknad ${command.søknadId}")
        }
        val søknad = sak.søknader.single { it.id == command.søknadId }
        val behandling = sak.hentÅpenSøknadsbehandlingForSøknad(
            command.søknadId,
        ).getOrNull()
        val eps = behandling?.grunnlagsdata?.bosituasjon
            ?.mapNotNull { it.eps }
            .orEmpty()
        val kode6Vurdering = sakStatistikkService.vurderKode6ForSøknad(søknad.søknadInnhold, epsFraBehandling = eps)
        return lagAvslag(command, sak).map {
            iverksettSøknadsbehandlingService.iverksett(it, kode6Vurdering)
            it.sak
        }
    }

    override fun genererBrevForhåndsvisning(command: AvslagSøknadCmd): Either<KunneIkkeLageDokument, Pair<Fnr, PdfA>> {
        val sak = sakService.hentSakForSøknad(command.søknadId).getOrElse {
            throw IllegalArgumentException("Fant ikke søknad ${command.søknadId}. Kan ikke avslå søknad pga. manglende dokumentasjon.")
        }
        val søknad = sak.søknader.single { it.id == command.søknadId }
        // TODO jah: Her gjenbruker vi ikke logikken for forhåndsvisning og faktisk brev. Det føles tungvindt å gå veien om Sak.avslåSøknadPgaManglendeDokumentasjon(...) for å generere brev.
        //  På sikt bør vi flytte avslag pga. manglende dokumentasjon i den vanlige søknadsbehandlingsflyten.
        val dok = IverksettSøknadsbehandlingDokumentCommand.Avslag(
            fødselsnummer = sak.fnr,
            saksnummer = sak.saksnummer,
            avslag = Avslag(
                avslagsgrunner = listOf(Avslagsgrunn.MANGLENDE_DOKUMENTASJON),
                harEktefelle = false,
                beregning = null,
                formuegrunnlag = null,
                halvtGrunnbeløpPerÅr = satsFactory.grunnbeløp(søknad.opprettet.toLocalDate(zoneIdOslo))
                    .halvtGrunnbeløpPerÅrAvrundet(),
            ),
            saksbehandler = command.saksbehandler,
            attestant = null,
            fritekst = command.fritekst,
            forventetInntektStørreEnn0 = false,
            satsoversikt = null,
            sakstype = sak.type,
        )
        return brevService.lagDokumentPdf(dok).map { Pair(sak.fnr, it.generertDokument) }
    }

    private fun lagAvslag(command: AvslagSøknadCmd, sak: Sak): Either<KunneIkkeAvslåSøknad, IverksattAvslåttSøknadsbehandlingResponse> {
        val manglerAdresse = personService.hentPerson(sak.fnr, sak.type).getOrElse {
            return KunneIkkeAvslåSøknad.FantIkkeAdresseTilBruker("Fant ikke bruker i PDL").left()
        }.adresse.isNullOrEmpty()
        if (manglerAdresse) {
            return KunneIkkeAvslåSøknad.FantIkkeAdresseTilBruker("Fant ikke adresse til bruker i PDL").left()
        }

        return sak.avslåSøknad(
            command = command,
            clock = clock,
            satsFactory = satsFactory,
            formuegrenserFactory = formuegrenserFactory,
            genererPdf = brevService::lagDokumentPdf,
            simulerUtbetaling = utbetalingService::simulerUtbetaling,
            lukkOppgave = {
                oppgaveService.lukkOppgave(
                    oppgaveId = it,
                    tilordnetRessurs = OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(command.saksbehandler.navIdent),
                ).mapLeft {
                    if (it.feilPgaAlleredeFerdigstilt()) {
                        log.warn("$ALLEREDE_FERDIGSTILT Kunne ikke lukke oppgave ved avslå pga manglende dokumentasjon fordi den allerede er lukket for søknad ${command.søknadId}, for sak ${sak.id}")
                    } else {
                        log.error("Kunne ikke lukke oppgave ved avslå pga manglende dokumentasjon for søknad ${command.søknadId}, for sak ${sak.id}. Feil var $it")
                    }
                    it
                }
            },
        )
    }
}
