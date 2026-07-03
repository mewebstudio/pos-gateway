package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;

/**
 * AbstractBaseAccount.
 *
 * <p>Base class for all gateway account credential types.</p>
 * <p>Holds the language setting shared by all accounts.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see IAccount
 */
public abstract class AbstractBaseAccount implements IAccount {
    private final Enums.Language language;

    /**
     * Constructs an account with the given language.
     *
     * @param language preferred API / UI language
     */
    protected AbstractBaseAccount(Enums.Language language) {
        this.language = language;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Enums.Language getLanguage() {
        return language;
    }
}
