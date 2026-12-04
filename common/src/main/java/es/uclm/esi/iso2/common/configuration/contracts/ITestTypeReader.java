package es.uclm.esi.iso2.common.configuration.contracts;

import es.uclm.esi.iso2.common.configuration.domain.TestType;

/**
 * Reads a test type for the notifications of UC02 (D93). It is a server-side contract for the Timer of C8, which acts
 * without a user: it has no requester, checks no permission and registers nothing in the audit log. It is wired only
 * into C8 and it never changes anything.
 */
public interface ITestTypeReader {
    /**
     * Gives the test type with that id.
     *
     * @param testTypeId the id of the test type
     * @return the test type, or {@code null} if the id is blank or there is no test type with it
     */
    TestType getTestTypeForNotifications(String testTypeId);
}
