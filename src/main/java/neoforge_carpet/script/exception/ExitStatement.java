package neoforge_carpet.script.exception;

import neoforge_carpet.script.value.Value;

import javax.annotation.Nullable;

/* Exception thrown to terminate execution mid expression (aka return statement) */
public class ExitStatement extends StacklessRuntimeException
{
    @Nullable
    public final Value retval;

    public ExitStatement(@Nullable Value value)
    {
        retval = value;
    }
}
