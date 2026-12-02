/**
 * The driving adapters: MVC controllers the gateway routes to, and {@link gym.member.controller.ShareMemberController}
 * for the other services. They translate a request into a call on a {@code gym.member.port.in} use case and
 * never hold business rules.
 */
package gym.member.controller;
