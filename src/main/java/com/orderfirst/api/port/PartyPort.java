package com.orderfirst.api.port;

import com.orderfirst.api.model.Address;
import com.orderfirst.api.model.Customer;
import com.orderfirst.api.model.Identity;
import com.orderfirst.api.model.Line;
import com.orderfirst.api.model.Score;

import java.util.Optional;

/** API Party (appy) : identification, recherche d'existence et création du client. */
public interface PartyPort {
    Optional<Customer> findByMsisdn(String msisdn);

    Optional<Customer> findById(String id);

    /** Recherche d'existence sur nom, prénom, date de naissance et pièce. */
    Optional<Customer> findExisting(Identity identity);

    Customer create(Identity identity, Address address, Score score);

    Customer update(String id, Identity identity, Address address, Score score);

    /**
     * Détail d'une ligne du client : offre, mensualité, type de SIM, options... (la liste des lignes du client peut
     * n'en donner qu'un résumé). Vide si la ligne n'appartient pas au client.
     *
     * @param msisdn N° de la ligne, chiffres seuls
     */
    default Optional<Line> line(final String customerId, final String msisdn) {
        return findById(customerId).flatMap(c -> c.getLines().stream().filter(l -> l.getMsisdn().equals(msisdn)).findFirst());
    }
}
